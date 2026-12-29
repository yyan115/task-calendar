// expect: branches
// A choice of which only one side is taken.
const sign = (value: number) => (value < 0 ? -1 : 1)

export const positive = sign(1)
