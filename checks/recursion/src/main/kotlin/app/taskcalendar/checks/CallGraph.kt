package app.taskcalendar.checks

import org.objectweb.asm.ClassReader
import org.objectweb.asm.ClassVisitor
import org.objectweb.asm.Handle
import org.objectweb.asm.MethodVisitor
import org.objectweb.asm.Opcodes

/** The package of the project, as class files write it. */
const val PROJECT = "app/taskcalendar/"

/** A method, named by the class that declares it, its name and its signature. */
data class Method(
    val owner: String,
    val name: String,
    val descriptor: String,
) {
    override fun toString() = "${owner.replace('/', '.')}.$name$descriptor"
}

/** What one class declares and what its methods call. */
class ClassInfo(
    val name: String,
    val parents: List<String>,
) {
    val methods = mutableMapOf<Method, MethodInfo>()
}

class MethodInfo {
    val calls = mutableSetOf<Method>()

    /** Calls through an interface or an overridable method, which may reach a subclass. */
    val virtual = mutableSetOf<Method>()

    /** Classes that are created here, such as the class of a suspending lambda. */
    val created = mutableSetOf<String>()

    /** Set for the code that Compose writes to draw a function again, which only Compose calls. */
    var redraws = false
}

private class CallReader(
    private val info: MethodInfo,
) : MethodVisitor(Opcodes.ASM9) {
    override fun visitMethodInsn(
        opcode: Int,
        owner: String,
        name: String,
        descriptor: String,
        isInterface: Boolean,
    ) {
        if (name == "updateChangedFlags") info.redraws = true
        val method = Method(owner, name, descriptor)
        info.calls += method
        val dynamic = opcode == Opcodes.INVOKEVIRTUAL || opcode == Opcodes.INVOKEINTERFACE
        // A call through a type of the language or a library may reach any lambda, which says
        // nothing about the project. Only the project's own types are followed to their subclasses.
        if (dynamic && owner.startsWith(PROJECT)) info.virtual += method
    }

    override fun visitInvokeDynamicInsn(
        name: String,
        descriptor: String,
        bootstrapMethodHandle: Handle,
        vararg bootstrapMethodArguments: Any,
    ) {
        // A lambda or a method reference runs the method that its handle names.
        bootstrapMethodArguments.filterIsInstance<Handle>().forEach {
            info.calls += Method(it.owner, it.name, it.desc)
        }
    }

    override fun visitTypeInsn(
        opcode: Int,
        type: String,
    ) {
        if (opcode == Opcodes.NEW) info.created += type
    }
}

/** Reads the methods of one compiled class. */
fun readClass(bytes: ByteArray): ClassInfo {
    var found: ClassInfo? = null
    val reader =
        object : ClassVisitor(Opcodes.ASM9) {
            override fun visit(
                version: Int,
                access: Int,
                name: String,
                signature: String?,
                superName: String?,
                interfaces: Array<out String>?,
            ) {
                found = ClassInfo(name, listOfNotNull(superName) + interfaces.orEmpty())
            }

            override fun visitMethod(
                access: Int,
                name: String,
                descriptor: String,
                signature: String?,
                exceptions: Array<out String>?,
            ): MethodVisitor {
                val owner = requireNotNull(found) { "A method before its class" }
                val info = MethodInfo()
                owner.methods[Method(owner.name, name, descriptor)] = info
                return CallReader(info)
            }
        }
    ClassReader(bytes).accept(reader, ClassReader.SKIP_DEBUG or ClassReader.SKIP_FRAMES)
    return requireNotNull(found) { "Not a class" }
}
