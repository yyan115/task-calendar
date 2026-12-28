# expect: E711
"""A comparison with None by equality."""


def missing(value: object) -> bool:
    """Tell whether there is no value."""
    return value == None
