fun positive(values: List<Int>) =
    values.forEach {
        if (it < 0) return@forEach
        if (it == 0) return@forEach
        println(it)
    }
