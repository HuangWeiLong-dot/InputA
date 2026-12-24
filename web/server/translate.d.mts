import type { IncomingMessage, ServerResponse } from 'node:http'

export function createTranslationProxy(): (
  req: IncomingMessage,
  res: ServerResponse,
  next?: () => void,
) => Promise<void>
export function translateWord(text: string, source: string, target: string): Promise<string | null>
export function parseYoudaoWord(root: unknown, text: string): string | null
export function parseBingTranslation(body: string): string | null
