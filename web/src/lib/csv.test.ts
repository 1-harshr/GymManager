import { describe, expect, it } from 'vitest'
import { parseAmount, parseMembersCsv, readDuration } from './csv'
import type { Plan } from './types'

const today = '2026-11-13'
const plan = (id: string, name: string, value: number, unit: 'DAYS' | 'MONTHS', price: number): Plan => ({
  id,
  name,
  duration_value: value,
  duration_unit: unit,
  default_price: price,
  is_archived: false,
})
const plans = [plan('m1', 'Monthly', 1, 'MONTHS', 1000), plan('q3', 'Quarterly Saver', 3, 'MONTHS', 2700), plan('t1', 'Trial', 1, 'DAYS', 0)]
const parse = (csv: string) => parseMembersCsv(csv, today, [], plans)

describe('import amounts and lengths', () => {
  it('reads rupees however they are written', () => {
    expect(parseAmount('₹1,200')).toBe(1200)
    expect(parseAmount('Rs. 500')).toBe(500)
    expect(parseAmount('INR 999.50')).toBe(1000)
    expect(parseAmount('five hundred')).toBeNull()
  })
  it('reads plan lengths', () => {
    expect(readDuration('Half-yearly')).toEqual({ value: 6, unit: 'MONTHS' })
    expect(readDuration('3m')).toEqual({ value: 3, unit: 'MONTHS' })
    expect(readDuration('1 yr')).toEqual({ value: 12, unit: 'MONTHS' })
    expect(readDuration('15 days')).toEqual({ value: 15, unit: 'DAYS' })
    expect(readDuration('Gold')).toBeNull()
  })
})

describe('importing members with their plans', () => {
  it('matches a plan by name, any case, and counts it paid when nothing says otherwise', () => {
    const r = parse('Name,Plan,End date\nRavi,MONTHLY,30/11/2026\n')
    expect(r.members[0].membership).toEqual({
      plan_id: 'm1',
      plan_name: 'Monthly',
      start_date: '2026-11-01',
      end_date: '2026-11-30',
      price: 1000,
      discount: 0,
      payment: { amount: 1000, mode: 'CASH', paid_on: '2026-11-01' },
    })
    expect(r.withPlanCount).toBe(1)
    expect(r.unmatchedPlans).toEqual([])
  })
  it('matches a plan by length when the name differs', () => {
    const r = parse('Name,Package,Valid till\nAsha,3 months,31/12/2026\n')
    expect(r.members[0].membership).toMatchObject({ plan_id: 'q3', plan_name: 'Quarterly Saver', start_date: '2026-10-01', price: 2700 })
  })
  it('works out the end from the start and the plan', () => {
    const r = parse('Name,Plan,Start date\nRavi,Monthly,15/11/2026\n')
    expect(r.members[0].membership).toMatchObject({ start_date: '2026-11-15', end_date: '2026-12-14' })
    expect(r.members[0].membership?.payment?.paid_on).toBe(today)
  })
  it('keeps a plan it does not know as written, and lists it once', () => {
    const r = parse('Name,Plan,End date,Joined on\nRavi,Gold,30/11/2026,01/11/2026\nAsha,Gold,30/12/2026,\n')
    expect(r.members[0].membership).toMatchObject({ plan_id: null, plan_name: 'Gold', start_date: '2026-11-01', price: 0 })
    expect(r.members[0].membership?.payment).toBeUndefined()
    expect(r.members[1].membership).toMatchObject({ start_date: '2026-12-30', end_date: '2026-12-30' })
    expect(r.unmatchedPlans).toEqual(['Gold'])
  })
  it('a known length with no plan still dates the membership', () => {
    const r = parse('Name,Plan,End date\nRavi,6 months,30/04/2027\n')
    expect(r.members[0].membership).toMatchObject({ plan_id: null, plan_name: '6 months', start_date: '2026-11-01' })
    expect(r.unmatchedPlans).toEqual(['6 months'])
  })
  it('names a membership without a plan', () => {
    const r = parseMembersCsv('Name,End date,Due\nRavi,30/11/2026,500\n', today, [], plans, 'सदस्यता')
    expect(r.members[0].membership).toMatchObject({ plan_name: 'सदस्यता', price: 500 })
    expect(r.members[0].membership?.payment).toBeUndefined()
  })
  it('combines fee, paid and due', () => {
    const r = parse(
      'Name,Plan,End date,Fee,Paid,Due\n' +
        'A,Monthly,30/11/2026,,,300\n' +
        'B,Monthly,30/11/2026,,400,\n' +
        'C,Monthly,30/11/2026,,400,300\n' +
        'D,Monthly,30/11/2026,1200,,200\n' +
        'E,Monthly,30/11/2026,500,800,\n' +
        'F,Monthly,30/11/2026,,,1500\n',
    )
    const got = r.members.map((m) => [m.membership?.price, m.membership?.payment?.amount ?? 0])
    expect(got).toEqual([
      [1000, 700],
      [1000, 400],
      [700, 400],
      [1200, 1000],
      [800, 800],
      [1000, 0],
    ])
  })
  it('adds members without a membership when the dates do not work', () => {
    const r = parse('Name,Plan,Start date,End date\nRavi,Gold,,\nAsha,Monthly,05/12/2026,01/12/2026\nKabir,,,\n')
    expect(r.members.map((m) => m.membership)).toEqual([null, null, null])
    expect(r.issues.map((i) => [i.kind, i.name, i.skipped])).toEqual([
      ['NO_END_DATE', 'Ravi', false],
      ['END_BEFORE_START', 'Asha', false],
    ])
  })
  it('warns about dates and amounts it cannot read', () => {
    const r = parse('Name,Plan,Start date,End date,Due\nRavi,Monthly,soon,30/11/2026,lots\n')
    expect(r.issues.map((i) => [i.kind, i.value])).toEqual([
      ['BAD_START_DATE', 'soon'],
      ['BAD_AMOUNT', 'lots'],
    ])
    expect(r.members[0].membership).toMatchObject({ start_date: '2026-11-01', price: 1000 })
    const bad = parse('Name,End date\nAsha,someday\n')
    expect(bad.issues.map((i) => i.kind)).toEqual(['BAD_END_DATE', 'NO_END_DATE'])
  })
})
