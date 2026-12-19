import { createHash } from 'node:crypto'
import { readFileSync, writeFileSync } from 'node:fs'

let html = readFileSync('dist/index.html', 'utf-8')

html = html.replace(/(src|href)="(\/assets\/[^"]+\.(js|css))"/g, (match, attr, file) => {
  const content = readFileSync('dist' + file)
  const hash = createHash('sha384').update(content).digest('base64')
  return attr + '="' + file + '" integrity="sha384-' + hash + '"'
})

writeFileSync('dist/index.html', html)
