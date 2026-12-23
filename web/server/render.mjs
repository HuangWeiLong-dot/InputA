import { createServer } from 'node:http'
import { handlePagesRequest } from './pages.mjs'

createServer(handlePagesRequest).listen(Number(process.env.PORT ?? 4173), '0.0.0.0')
