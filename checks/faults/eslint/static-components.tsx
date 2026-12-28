// expect: react-hooks/static-components
export function Outer() {
  const Inner = () => <p />
  return <Inner />
}
