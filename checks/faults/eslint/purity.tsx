// expect: react-hooks/purity
export function Clock() {
  return <p>{Date.now()}</p>
}
