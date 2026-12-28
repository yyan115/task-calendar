/** The words of a failure that was thrown, whatever was thrown. */
export const messageOf = (failure: unknown) => (failure instanceof Error ? failure.message : String(failure))
