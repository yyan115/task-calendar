// Reports a function that calls itself by name (NASA Power of Ten, rule 1). ESLint has no rule for it.

function nameOf(node) {
  if (node.id?.name) return node.id.name
  const parent = node.parent
  return parent?.type === 'VariableDeclarator' && parent.id.type === 'Identifier' ? parent.id.name : null
}

export default {
  meta: {
    type: 'problem',
    schema: [],
    messages: { recursion: "'{{name}}' calls itself. Use a loop with a fixed upper bound." },
  },
  create(context) {
    const stack = []
    const enter = (node) => stack.push(nameOf(node))
    const leave = () => stack.pop()
    return {
      FunctionDeclaration: enter,
      'FunctionDeclaration:exit': leave,
      FunctionExpression: enter,
      'FunctionExpression:exit': leave,
      ArrowFunctionExpression: enter,
      'ArrowFunctionExpression:exit': leave,
      CallExpression(node) {
        const { callee } = node
        if (callee.type === 'Identifier' && stack.includes(callee.name)) {
          context.report({ node, messageId: 'recursion', data: { name: callee.name } })
        }
      },
    }
  },
}
