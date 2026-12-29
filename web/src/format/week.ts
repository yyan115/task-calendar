// The first day of the week, from the setting or the language of the browser.
import { DAYS_PER_WEEK } from '../constants'
import { getSettings, type WeekStart } from '../settings'
import { addDays, fromIso, sevenDaysFrom } from './dates'
import { formatter } from './formatter'

/** Days numbered as Date numbers them. */
const SUNDAY = 0
const MONDAY = 1
const SATURDAY = 6

/** The six weeks of a month view. */
const WEEKS_SHOWN = 6

const fixed: Record<Exclude<WeekStart, 'system'>, number> = { monday: MONDAY, sunday: SUNDAY, saturday: SATURDAY }

/** The weeks of languages that start on a Sunday or a Saturday, for browsers that do not tell. */
const sundayRegions = new Set(
  'AG AS BD BR BS BT BW BZ CA CO DM DO ET GT GU HK HN ID IL IN JM JP KE KH KR LA MH MM MO MT MX MZ NI NP PA PE PH PK PR PT PY SA SG SV TH TT TW UM US VE VI WS YE ZA ZW'.split(
    ' ',
  ),
)
const saturdayRegions = new Set('AE AF BH DJ DZ EG IQ IR JO KW LY OM QA SD SY'.split(' '))

interface WeekLocale extends Intl.Locale {
  getWeekInfo?: () => { firstDay: number }
  weekInfo?: { firstDay: number }
}

function regionFirstDay(region: string): number {
  if (sundayRegions.has(region)) return SUNDAY
  return saturdayRegions.has(region) ? SATURDAY : MONDAY
}

/** The first day of the week in the language of the browser. */
function languageFirstDay(): number {
  const locale = new Intl.Locale(formatter({}).resolvedOptions().locale).maximize() as WeekLocale
  const info = locale.getWeekInfo?.() ?? locale.weekInfo
  // Intl numbers Sunday as 7.
  return info ? info.firstDay % DAYS_PER_WEEK : regionFirstDay(String(locale.region))
}

/** The first day of the week as the number that Date uses: 0 is Sunday. */
export function firstDay(): number {
  const { weekStart } = getSettings()
  return weekStart === 'system' ? languageFirstDay() : fixed[weekStart]
}

/** The first day of the week that holds a date. */
export const startOfWeek = (iso: string) =>
  addDays(iso, -((fromIso(iso).getDay() - firstDay() + DAYS_PER_WEEK) % DAYS_PER_WEEK))

export const weekDays = (iso: string) => sevenDaysFrom(startOfWeek(iso))

/** The six weeks that cover a month, starting on the first day of the week. */
export function monthGrid(month: string): string[] {
  const start = startOfWeek(`${month}-01`)
  return Array.from({ length: WEEKS_SHOWN * DAYS_PER_WEEK }, (_, index) => addDays(start, index))
}
