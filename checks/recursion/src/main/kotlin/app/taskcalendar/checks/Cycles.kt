package app.taskcalendar.checks

/** The methods that the project runs when a lambda class is used. */
private val entryPoints = setOf("invoke", "invokeSuspend")

/** The classes under which the compiler keeps the state of a suspended function. */
private val continuations =
    setOf(
        "kotlin/coroutines/jvm/internal/ContinuationImpl",
        "kotlin/coroutines/jvm/internal/RestrictedContinuationImpl",
    )

/** The methods that each method of the project can reach in one step. */
fun edgesOf(classes: Collection<ClassInfo>): Map<Method, Set<Method>> {
    val byName = classes.associateBy { it.name }
    val children = mutableMapOf<String, MutableList<ClassInfo>>()
    for (child in classes) {
        for (parent in child.parents) children.getOrPut(parent) { mutableListOf() } += child
    }
    val declared = classes.flatMap { it.methods.keys }.toSet()

    fun overrides(method: Method): List<Method> {
        val found = mutableListOf<Method>()
        val open = ArrayDeque(children[method.owner].orEmpty())
        // Each class is below another once, which bounds the walk.
        for (step in 0..classes.size * classes.size) {
            val child = open.removeFirstOrNull() ?: break
            found += method.copy(owner = child.name)
            open.addAll(children[child.name].orEmpty())
        }
        return found
    }

    fun lambdasIn(name: String): List<Method> =
        byName[name]
            ?.takeIf { '$' in it.name }
            ?.methods
            ?.keys
            ?.filter { it.name in entryPoints }
            .orEmpty()

    return classes
        .flatMap { it.methods.entries }
        .associate { (method, info) ->
            // What the compiler writes to draw a function again or to resume it after a suspension
            // calls back into it, and is not recursion.
            val resumes = byName.getValue(method.owner).parents.any { it in continuations }
            val reached =
                if (info.redraws || resumes) {
                    emptyList()
                } else {
                    // A lambda that makes a new one of itself to run is how coroutines start.
                    val others = info.created.filter { it != method.owner }
                    info.calls + info.virtual.flatMap(::overrides) + others.flatMap(::lambdasIn)
                }
            method to reached.filter { it in declared }.toSet()
        }
}

/** The order in which a depth first walk finishes with each method. */
private fun finishOrder(edges: Map<Method, Set<Method>>): List<Method> {
    val order = mutableListOf<Method>()
    val seen = mutableSetOf<Method>()
    for (start in edges.keys) {
        if (!seen.add(start)) continue
        val open = ArrayDeque(listOf(start to edges.getValue(start).iterator()))
        // Every step takes an edge or leaves a method, which bounds the walk.
        for (step in 0..edges.size + edges.values.sumOf { it.size }) {
            val (method, next) = open.lastOrNull() ?: break
            if (next.hasNext()) {
                val target = next.next()
                if (seen.add(target)) open.addLast(target to edges.getValue(target).iterator())
            } else {
                open.removeLast()
                order += method
            }
        }
    }
    return order
}

private fun reversed(edges: Map<Method, Set<Method>>): Map<Method, List<Method>> =
    edges.entries
        .flatMap { (from, targets) -> targets.map { it to from } }
        .groupBy({ it.first }, { it.second })

/** The methods that reach [start] and are not in another group, which are added to [placed]. */
private fun groupOf(
    start: Method,
    callers: Map<Method, List<Method>>,
    placed: MutableSet<Method>,
): List<Method> {
    val group = mutableListOf(start)
    var next = 0
    // The group grows by methods that were not placed, at most once each.
    for (step in 0..callers.size) {
        if (next == group.size) break
        callers[group[next++]].orEmpty().forEach { if (placed.add(it)) group += it }
    }
    return group
}

/** The groups of methods that call each other, directly or through others. */
fun cycles(edges: Map<Method, Set<Method>>): List<List<Method>> {
    val callers = reversed(edges)
    val placed = mutableSetOf<Method>()
    val groups = mutableListOf<List<Method>>()
    for (start in finishOrder(edges).asReversed()) {
        if (!placed.add(start)) continue
        val group = groupOf(start, callers, placed)
        if (group.size > 1 || start in edges.getValue(start)) groups += group
    }
    return groups
}
