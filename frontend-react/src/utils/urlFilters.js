/** The filters a link put in the address, e.g. /alerts?status=OPEN. Anything not in `names` is ignored. */
export function filtersFromUrl(searchParams, names) {
  return Object.fromEntries(names.filter((n) => searchParams.get(n)).map((n) => [n, searchParams.get(n)]));
}
