test('adds one and one', () => {
  vi.mock('../src/api')
  expect(1 + 1).toBe(2)
})
