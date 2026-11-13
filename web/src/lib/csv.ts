/**
 * Members from a spreadsheet saved as CSV, read the way the phone app reads it: flexible column names,
 * day-first dates, Indian mobile numbers, and rows whose phone is already on file skipped.
 */
import { normalizeIndianPhone } from './domain'
import type { DurationUnit, Gender, Plan } from './types'
import { addDays, addMonths, membershipEndDate, type IsoDate } from './dates'

export const TEMPLATE = '﻿Name,Phone,Plan,End date,Due,Gender,Date of birth,Joined on,Notes\r\n'

/** What a membership is called when the file names no plan. */
export const DEFAULT_PLAN_NAME = 'Membership'

export type IssueKind =
  | 'NO_NAME'
  | 'DUPLICATE_PHONE'
  | 'BAD_PHONE'
  | 'BAD_GENDER'
  | 'BAD_BIRTH_DATE'
  | 'BAD_JOIN_DATE'
  | 'BAD_START_DATE'
  | 'BAD_END_DATE'
  | 'BAD_AMOUNT'
  | 'NO_END_DATE'
  | 'END_BEFORE_START'

export interface Issue {
  line: number
  kind: IssueKind
  name: string
  value: string
  /** Skipped rows aren't added; the rest are, with the bad value left out. */
  skipped: boolean
}

export interface NewMember {
  name: string
  phone: string | null
  gender: Gender | null
  date_of_birth: IsoDate | null
  joined_on: IsoDate
  notes: string | null
  /** The membership they already have, shaped as import_members takes it. */
  membership: NewMembership | null
}

export interface NewMembership {
  plan_id: string | null
  plan_name: string
  start_date: IsoDate
  end_date: IsoDate
  price: number
  discount: 0
  payment?: { amount: number; mode: 'CASH'; paid_on: IsoDate }
}

export interface ParseResult {
  rows: number
  members: NewMember[]
  issues: Issue[]
  /** How many members come with a membership. */
  withPlanCount: number
  /** Plan names in the file that match none of the gym's plans, once each, in file order. */
  unmatchedPlans: string[]
}

export class CsvError extends Error {}

type Column = Exclude<keyof NewMember, 'membership'> | 'plan' | 'start' | 'end' | 'fee' | 'paid' | 'due'

const COLUMNS: Record<Column, string[]> = {
  name: ['name', 'full name', 'member', 'member name', 'naam'],
  phone: ['phone', 'mobile', 'phone number', 'mobile number', 'mobile no', 'phone no', 'contact', 'contact number', 'number'],
  gender: ['gender', 'sex'],
  date_of_birth: ['date of birth', 'dob', 'birthday', 'birth date', 'birthdate'],
  joined_on: ['joined', 'joined on', 'join date', 'joining date', 'date of joining', 'doj', 'admission date'],
  notes: ['notes', 'note', 'remarks', 'remark', 'comments'],
  plan: ['plan', 'plan name', 'membership', 'package'],
  start: ['start', 'start date', 'starts on', 'from', 'valid from', 'membership start'],
  end: ['end', 'end date', 'ends on', 'expiry', 'expiry date', 'expires', 'expires on', 'valid till', 'valid until', 'valid upto', 'renewal date'],
  fee: ['fee', 'fees', 'price', 'amount', 'plan fee', 'total'],
  paid: ['paid', 'amount paid', 'paid amount', 'received'],
  due: ['due', 'dues', 'balance', 'pending', 'amount due', 'outstanding'],
}

/** Quoted fields, doubled quotes, and any line ending. */
export function parseCsv(text: string): string[][] {
  const body = text.replace(/^﻿/, '')
  const firstLine = body.split(/\r\n|\n|\r/, 1)[0] ?? ''
  const sep = (firstLine.match(/;/g)?.length ?? 0) > (firstLine.match(/,/g)?.length ?? 0) ? ';' : ','
  const rows: string[][] = []
  let row: string[] = []
  let cell = ''
  let quoted = false
  for (let i = 0; i < body.length; i++) {
    const c = body[i]
    if (quoted) {
      if (c === '"' && body[i + 1] === '"') (cell += '"', i++)
      else if (c === '"') quoted = false
      else cell += c
    } else if (c === '"') quoted = true
    else if (c === sep) (row.push(cell), (cell = ''))
    else if (c === '\r' || c === '\n') {
      if (c === '\r' && body[i + 1] === '\n') i++
      row.push(cell)
      rows.push(row)
      row = []
      cell = ''
    } else cell += c
  }
  if (cell !== '' || row.length) (row.push(cell), rows.push(row))
  return rows
}

const MONTHS = ['jan', 'feb', 'mar', 'apr', 'may', 'jun', 'jul', 'aug', 'sep', 'oct', 'nov', 'dec']

/** "2026-11-05", "5/11/2026", "05-11-26", "5 Nov 2026", "5-Nov-2026"; day first. Null if not a real date. */
export function parseDate(raw: string, today: IsoDate): IsoDate | null {
  const s = raw.trim()
  let y: number, m: number, d: number
  let match = s.match(/^(\d{4})-(\d{1,2})-(\d{1,2})$/)
  if (match) [y, m, d] = [Number(match[1]), Number(match[2]), Number(match[3])]
  else if ((match = s.match(/^(\d{1,2})[/.-](\d{1,2})[/.-](\d{2}|\d{4})$/))) [d, m, y] = [Number(match[1]), Number(match[2]), Number(match[3])]
  else if ((match = s.match(/^(\d{1,2})[\s-]+([A-Za-z]{3,})[\s-]+(\d{2}|\d{4})$/))) {
    const month = MONTHS.indexOf(match[2].slice(0, 3).toLowerCase())
    if (month < 0) return null
    ;[d, m, y] = [Number(match[1]), month + 1, Number(match[3])]
  } else return null
  if (y < 100) {
    const century = Math.floor(Number(today.slice(0, 4)) / 100) * 100
    y = century + y > Number(today.slice(0, 4)) ? century - 100 + y : century + y
  }
  const date = new Date(Date.UTC(y, m - 1, d))
  if (date.getUTCFullYear() !== y || date.getUTCMonth() !== m - 1 || date.getUTCDate() !== d) return null
  return date.toISOString().slice(0, 10)
}

/** Whole rupees from "₹1,200", "Rs. 500" or "999.50" (rounded); null if it isn't an amount. */
export function parseAmount(raw: string): number | null {
  const s = raw.toLowerCase().replace(/₹|rs\.?|inr|,|\s/g, '')
  if (!/^\d+(\.\d+)?$/.test(s)) return null
  return Math.round(Number(s))
}

export interface Duration {
  value: number
  unit: DurationUnit
}

/** A plan's length from how gyms write it: "Monthly", "3 months", "6m", "1 yr", "15 days". */
export function readDuration(text: string): Duration | null {
  const s = text.toLowerCase().replace(/[\s-]+/g, ' ').trim()
  if (s === 'monthly') return { value: 1, unit: 'MONTHS' }
  if (s === 'quarterly') return { value: 3, unit: 'MONTHS' }
  if (s === 'half yearly') return { value: 6, unit: 'MONTHS' }
  if (['yearly', 'annual', 'annually'].includes(s)) return { value: 12, unit: 'MONTHS' }
  let m = s.match(/^(\d+)\s*(m|mo|mon|month|months|mnth|mths)$/)
  if (m) return { value: Number(m[1]), unit: 'MONTHS' }
  if ((m = s.match(/^(\d+)\s*(y|yr|yrs|year|years)$/))) return { value: 12 * Number(m[1]), unit: 'MONTHS' }
  if ((m = s.match(/^(\d+)\s*(d|day|days)$/))) return { value: Number(m[1]), unit: 'DAYS' }
  return null
}

/** The gym's plan the file means, by name and then by length, and the length to date the membership by. */
function matchPlan(text: string, plans: Plan[]): { plan: Plan | null; duration: Duration | null } {
  const key = (s: string) => s.toLowerCase().replace(/[\s-]+/g, ' ').trim()
  const byName = plans.find((p) => key(p.name) === key(text))
  if (byName) return { plan: byName, duration: { value: byName.duration_value, unit: byName.duration_unit } }
  const duration = readDuration(text)
  const byLength = duration ? plans.find((p) => p.duration_value === duration.value && p.duration_unit === duration.unit) : undefined
  return { plan: byLength ?? null, duration }
}

/** The first day of a membership of [d] that ends on [end]. */
function startFor(end: IsoDate, d: Duration): IsoDate {
  const after = addDays(end, 1)
  return d.unit === 'DAYS' ? addDays(after, -d.value) : addMonths(after, -d.value)
}

function parseGender(raw: string): Gender | null | undefined {
  const v = raw.trim().toLowerCase()
  if (!v) return null
  if (['m', 'male', 'man', 'boy', 'purush'].includes(v)) return 'MALE'
  if (['f', 'female', 'woman', 'girl', 'mahila'].includes(v)) return 'FEMALE'
  if (['o', 'other', 'others'].includes(v)) return 'OTHER'
  return undefined
}

/**
 * [plans] are the gym's active plans, matched against the Plan column. A row with any of Plan, Start,
 * End, Fee, Paid or Due comes in with that membership; without Paid or Due it counts as paid in full.
 */
export function parseMembersCsv(
  text: string,
  today: IsoDate,
  existingPhones: (string | null)[],
  plans: Plan[] = [],
  defaultPlanName = DEFAULT_PLAN_NAME,
): ParseResult {
  const table = parseCsv(text)
  if (table.length === 0 || table[0].every((c) => !c.trim())) throw new CsvError('The file is empty.')
  const header = table[0].map((h) => h.trim().toLowerCase().replace(/[_.]/g, ' ').replace(/\s+/g, ' '))
  const col = Object.fromEntries(
    (Object.keys(COLUMNS) as Column[]).map((key) => [key, header.findIndex((h) => COLUMNS[key].includes(h))]),
  ) as Record<Column, number>
  if (col.name < 0) throw new CsvError('Couldn’t find a Name column. The first row should be the column names, such as Name, Phone, Gender.')

  const seen = new Set(existingPhones.map(normalizeIndianPhone).filter(Boolean))
  const members: NewMember[] = []
  const issues: Issue[] = []
  const unmatched: string[] = []
  let rows = 0
  table.slice(1).forEach((cells, i) => {
    if (cells.every((c) => !c.trim())) return
    rows++
    const line = i + 2
    const get = (k: Column) => (col[k] >= 0 ? (cells[col[k]] ?? '').trim() : '')
    const name = get('name').replace(/\s+/g, ' ')
    if (!name) return void issues.push({ line, kind: 'NO_NAME', name: '', value: '', skipped: true })
    let phone: string | null = null
    const rawPhone = get('phone')
    if (rawPhone) {
      phone = normalizeIndianPhone(rawPhone)
      if (!phone) issues.push({ line, kind: 'BAD_PHONE', name, value: rawPhone, skipped: false })
      else if (seen.has(phone)) return void issues.push({ line, kind: 'DUPLICATE_PHONE', name, value: phone, skipped: true })
      else seen.add(phone)
    }
    const gender = parseGender(get('gender'))
    if (gender === undefined) issues.push({ line, kind: 'BAD_GENDER', name, value: get('gender'), skipped: false })
    const rawDob = get('date_of_birth')
    const dob = rawDob ? parseDate(rawDob, today) : null
    if (rawDob && !dob) issues.push({ line, kind: 'BAD_BIRTH_DATE', name, value: rawDob, skipped: false })
    const rawJoined = get('joined_on')
    const joined = rawJoined ? parseDate(rawJoined, today) : null
    if (rawJoined && !joined) issues.push({ line, kind: 'BAD_JOIN_DATE', name, value: rawJoined, skipped: false })
    const warn = (kind: IssueKind, value = '') => issues.push({ line, kind, name, value, skipped: false })

    const planText = get('plan').replace(/\s+/g, ' ')
    const hasPlanInfo = (['plan', 'start', 'end', 'fee', 'paid', 'due'] as Column[]).some((k) => get(k))
    const date = (k: Column, bad: IssueKind) => {
      const raw = get(k)
      const value = raw ? parseDate(raw, today) : null
      if (raw && !value) warn(bad, raw)
      return value
    }
    const amount = (k: Column) => {
      const raw = get(k)
      const value = raw ? parseAmount(raw) : null
      if (raw && value === null) warn('BAD_AMOUNT', raw)
      return value
    }
    const startCell = date('start', 'BAD_START_DATE')
    const endCell = date('end', 'BAD_END_DATE')
    const fee = amount('fee')
    const paidCell = amount('paid')
    const dueCell = amount('due')

    let membership: NewMembership | null = null
    if (hasPlanInfo) {
      const { plan, duration } = planText ? matchPlan(planText, plans) : { plan: null, duration: null }
      if (planText && !plan && !unmatched.includes(planText)) unmatched.push(planText)
      const end = endCell ?? (startCell && duration ? membershipEndDate(startCell, duration.value, duration.unit) : null)
      if (!end) warn('NO_END_DATE')
      else {
        const start = startCell ?? (duration ? startFor(end, duration) : joined && joined <= end ? joined : end)
        if (start > end) warn('END_BEFORE_START')
        else {
          let price = fee ?? (paidCell !== null && dueCell !== null ? paidCell + dueCell : null) ?? plan?.default_price ?? dueCell ?? paidCell ?? 0
          const paid = Math.max(0, paidCell ?? (dueCell !== null ? price - dueCell : price))
          if (paid > price) price = paid
          membership = {
            plan_id: plan?.id ?? null,
            plan_name: plan?.name ?? (planText || defaultPlanName),
            start_date: start,
            end_date: end,
            price,
            discount: 0,
            ...(paid > 0 ? { payment: { amount: paid, mode: 'CASH' as const, paid_on: start < today ? start : today } } : {}),
          }
        }
      }
    }

    members.push({ name, phone, gender: gender ?? null, date_of_birth: dob, joined_on: joined ?? today, notes: get('notes') || null, membership })
  })
  return { rows, members, issues, withPlanCount: members.filter((m) => m.membership).length, unmatchedPlans: unmatched }
}
