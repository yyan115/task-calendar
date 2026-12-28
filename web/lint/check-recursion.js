// Fails when functions call each other in a circle, directly or through others, in any file
// (NASA Power of Ten, rule 1). ESLint sees one file at a time, so this reads the whole program.

import path from 'node:path'
import process from 'node:process'
import ts from 'typescript'

/** Every node below another, without recursion. */
function* descendants(root) {
  const open = [root]
  for (const node of open) {
    yield node
    ts.forEachChild(node, (child) => {
      open.push(child)
    })
  }
}

/** The function that a name stands for, or nothing when it is not one of the project. */
function functionOf(checker, name) {
  let symbol = checker.getSymbolAtLocation(name)
  if (!symbol) return undefined
  if (symbol.flags & ts.SymbolFlags.Alias) symbol = checker.getAliasedSymbol(symbol)
  const declaration = symbol.valueDeclaration
  if (!declaration || declaration.getSourceFile().isDeclarationFile) return undefined
  if (ts.isFunctionLike(declaration)) return declaration
  const value = ts.isVariableDeclaration(declaration) ? declaration.initializer : undefined
  return value && ts.isFunctionLike(value) ? value : undefined
}

/** The names that a node runs: what it calls, the components it renders and the functions it hands on. */
function namesRun(node) {
  if (ts.isCallExpression(node)) return [node.expression, ...node.arguments]
  if (ts.isJsxOpeningElement(node) || ts.isJsxSelfClosingElement(node)) return [node.tagName]
  return []
}

/** The function that a node is written in. */
function enclosing(node) {
  for (let parent = node.parent; parent; parent = parent.parent) {
    if (ts.isFunctionLike(parent)) return parent
  }
  return undefined
}

function graphOf(program) {
  const checker = program.getTypeChecker()
  const graph = new Map()
  const sources = program.getSourceFiles().filter((file) => !file.isDeclarationFile)
  for (const node of sources.flatMap((file) => [...descendants(file)])) {
    const caller = namesRun(node).length > 0 ? enclosing(node) : undefined
    if (!caller) continue
    const callees = graph.get(caller) ?? new Set()
    for (const name of namesRun(node)) {
      const target = functionOf(checker, ts.isPropertyAccessExpression(name) ? name.name : name)
      if (target) callees.add(target)
    }
    graph.set(caller, callees)
  }
  return graph
}

/** Whether a function can reach itself. */
function reachesItself(graph, start) {
  const seen = new Set()
  const open = [...(graph.get(start) ?? [])]
  for (const next of open) {
    if (next === start) return true
    if (seen.has(next)) continue
    seen.add(next)
    open.push(...(graph.get(next) ?? []))
  }
  return false
}

function where(node) {
  const file = node.getSourceFile()
  const { line } = file.getLineAndCharacterOfPosition(node.getStart())
  return `${path.relative(process.cwd(), file.fileName)}:${String(line + 1)}`
}

const folder = path.resolve(process.argv[2] ?? '.')
const config = ts.getParsedCommandLineOfConfigFile(path.join(folder, 'tsconfig.json'), undefined, {
  ...ts.sys,
  onUnRecoverableConfigFileDiagnostic: (diagnostic) => {
    throw new Error(String(diagnostic.messageText))
  },
})
const graph = graphOf(ts.createProgram(config.fileNames, config.options))
const found = [...graph.keys()].filter((node) => reachesItself(graph, node))
const report = found.map((node) => `${where(node)}: a function that calls itself\n`)
process.stdout.write(`${report.join('')}${String(found.length)} recursion problems\n`)
process.exitCode = found.length > 0 || graph.size === 0 ? 1 : 0
