// expect: react-hooks/immutability
export function Mutates(props: { count: number }) {
  props.count = 1
  return <p>{props.count}</p>
}
