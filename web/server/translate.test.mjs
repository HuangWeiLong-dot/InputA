import assert from 'node:assert/strict'
import test from 'node:test'
import { parseBingTranslation, parseYoudaoWord, translateWord } from './translate.mjs'

test('parses Youdao ec senses and truncates the first colon group', () => {
  const root = {
    ec: {
      word: [{
        trs: [{
          tr: [{ l: { i: ['1.书。书籍；本子，簿册'] } }],
        }],
      }],
    },
  }
  assert.equal(parseYoudaoWord(root, 'book'), '书，书籍')
})

test('parses Youdao jc senses with part of speech', () => {
  const root = {
    jc: {
      word: [{
        trs: [{
          pos: '名',
          tr: [{ l: { i: ['学习，用功'] } }],
        }],
      }],
    },
  }
  assert.equal(parseYoudaoWord(root, '勉強'), '名 学习，用功')
})

test('falls back to web_trans for other languages', () => {
  const root = {
    web_trans: {
      'web-translation': [
        { key: 'bonjour', trans: [{ value: '你好' }], '@same': 'true' },
      ],
    },
  }
  assert.equal(parseYoudaoWord(root, 'bonjour'), '你好')
})

test('parses Bing ttranslatev3 response', () => {
  const body = JSON.stringify([{ translations: [{ text: '你好' }] }])
  assert.equal(parseBingTranslation(body), '你好')
  assert.equal(parseBingTranslation('not json'), null)
  assert.equal(parseBingTranslation('[]'), null)
})

test('never translates a word into its own language', async () => {
  assert.equal(await translateWord('hello', 'en', 'en'), null)
  assert.equal(await translateWord('   ', 'en', 'zh'), null)
})
