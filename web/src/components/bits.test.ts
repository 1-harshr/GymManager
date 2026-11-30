import { describe, expect, it } from 'vitest'
import { groupIndian } from './bits'

describe('groupIndian', () => {
  it('puts commas the Indian way', () => {
    expect(['5', '1500', '15000', '150000', '1000000', '12345678'].map(groupIndian)).toEqual(['5', '1,500', '15,000', '1,50,000', '10,00,000', '1,23,45,678'])
  })
})
