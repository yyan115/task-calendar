/**
 * @name Resource that is never closed
 * @description A resource that is opened here, or by a function called here, is neither closed nor
 *              handed on. The queries that come with CodeQL report nothing of this kind in Kotlin.
 * @kind problem
 * @problem.severity error
 * @id task-calendar/unclosed-resource
 */

import java

/** A type that has to be closed. Streams that hold only memory have nothing to give back. */
class Resource extends RefType {
  Resource() {
    this.getASourceSupertype*().hasQualifiedName("java.lang", "AutoCloseable") and
    not this.hasQualifiedName("java.io",
      [
        "ByteArrayInputStream", "ByteArrayOutputStream", "CharArrayReader", "CharArrayWriter",
        "StringReader", "StringWriter"
      ])
  }
}

/** A method of the platform that opens a resource for its caller. */
predicate factory(Method method) {
  method.hasQualifiedName("java.sql", "DriverManager", "getConnection") or
  method.hasQualifiedName("java.sql", "Connection", ["createStatement", "prepareStatement"]) or
  method.hasQualifiedName("java.sql", ["Statement", "PreparedStatement"], "executeQuery")
}

/** Whether the expression opens a resource, itself or through the function that it calls. */
predicate opens(Expr expression) {
  expression.(ClassInstanceExpr).getConstructedType() instanceof Resource
  or
  exists(Method method | method = expression.(MethodCall).getMethod() |
    factory(method) or returnsOpened(method)
  )
}

/** Whether the function returns a resource that it has opened. */
predicate returnsOpened(Method method) {
  exists(ReturnStmt statement, Expr returned |
    statement.getEnclosingCallable() = method and returned = statement.getExpr()
  |
    opens(returned)
    or
    // A field is not opened by the function that reads it.
    exists(LocalVariableDecl variable, Expr value |
      returned = variable.getAnAccess() and value = variable.getAnAssignedValue() and opens(value)
    )
  )
}

/** Whether the use of an expression closes it or hands it on. */
predicate released(Expr use) {
  exists(MethodCall call | call.getMethod().hasName("use") and use = call.getArgument(0))
  or
  exists(MethodCall call | call.getMethod().hasName("close") and use = call.getQualifier())
  or
  exists(ReturnStmt statement | use = statement.getExpr())
  or
  exists(Field field | use = field.getAnAssignedValue())
  or
  // A resource that wraps another one closes it with itself.
  exists(ClassInstanceExpr wrapper |
    wrapper.getConstructedType() instanceof Resource and use = wrapper.getAnArgument()
  )
}

/** The expression itself, or a conversion of it that Kotlin adds around it. */
Expr converted(Expr inner) {
  result = inner or result.(CastingExpr).getExpr() = converted(inner)
}

from Expr opened
where
  opens(opened) and
  opened.getCompilationUnit().fromSource() and
  not released(converted(opened)) and
  not exists(Variable variable |
    converted(opened) = variable.getAnAssignedValue() and released(variable.getAnAccess())
  )
select opened, "This resource is never closed."
