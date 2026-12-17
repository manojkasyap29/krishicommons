import { Fragment } from 'react'

/**
 * A deliberately small Markdown subset renderer: headings, lists, tables,
 * blockquotes, paragraphs, and inline bold / italic / code.
 *
 * It builds React elements rather than setting innerHTML, so community-written
 * content can never inject markup — important for a platform where anyone posts.
 */

const INLINE = /(\*\*[^*]+\*\*|`[^`]+`|\*[^*\n]+\*)/g

function inline(text, keyPrefix = 'i') {
  const parts = String(text).split(INLINE).filter((p) => p !== '' && p !== undefined)
  return parts.map((part, index) => {
    const key = `${keyPrefix}-${index}`
    if (part.startsWith('**') && part.endsWith('**') && part.length > 4) {
      return <strong key={key}>{part.slice(2, -2)}</strong>
    }
    if (part.startsWith('`') && part.endsWith('`') && part.length > 2) {
      return (
        <code className="mono" key={key}>
          {part.slice(1, -1)}
        </code>
      )
    }
    if (part.startsWith('*') && part.endsWith('*') && part.length > 2) {
      return <em key={key}>{part.slice(1, -1)}</em>
    }
    return <Fragment key={key}>{part}</Fragment>
  })
}

const isTableRow = (line) => line.trim().startsWith('|')
const isDivider = (line) => /^\s*\|?[\s:|-]+\|[\s:|-]*$/.test(line) && line.includes('-')

const cells = (line) =>
  line
    .trim()
    .replace(/^\|/, '')
    .replace(/\|$/, '')
    .split('|')
    .map((c) => c.trim())

export default function Prose({ text, className = '' }) {
  if (!text) return null

  const lines = String(text).replace(/\r\n/g, '\n').split('\n')
  const blocks = []
  let i = 0

  while (i < lines.length) {
    const line = lines[i]

    // blank
    if (!line.trim()) {
      i += 1
      continue
    }

    // heading
    const heading = line.match(/^(#{1,4})\s+(.*)$/)
    if (heading) {
      const level = Math.min(4, Math.max(2, heading[1].length))
      const Tag = `h${level}`
      blocks.push(<Tag key={`h-${i}`}>{inline(heading[2], `h${i}`)}</Tag>)
      i += 1
      continue
    }

    // table
    if (isTableRow(line) && i + 1 < lines.length && isDivider(lines[i + 1])) {
      const header = cells(line)
      const rows = []
      i += 2
      while (i < lines.length && isTableRow(lines[i])) {
        rows.push(cells(lines[i]))
        i += 1
      }
      blocks.push(
        <div key={`t-${i}`} style={{ overflowX: 'auto' }}>
          <table>
            <thead>
              <tr>
                {header.map((cell, c) => (
                  <th key={c}>{inline(cell, `th${i}-${c}`)}</th>
                ))}
              </tr>
            </thead>
            <tbody>
              {rows.map((row, r) => (
                <tr key={r}>
                  {row.map((cell, c) => (
                    <td key={c}>{inline(cell, `td${r}-${c}`)}</td>
                  ))}
                </tr>
              ))}
            </tbody>
          </table>
        </div>,
      )
      continue
    }

    // unordered list
    if (/^\s*[-*]\s+/.test(line)) {
      const items = []
      while (i < lines.length && /^\s*[-*]\s+/.test(lines[i])) {
        items.push(lines[i].replace(/^\s*[-*]\s+/, ''))
        i += 1
      }
      blocks.push(
        <ul key={`ul-${i}`}>
          {items.map((item, index) => (
            <li key={index}>{inline(item, `uli${i}-${index}`)}</li>
          ))}
        </ul>,
      )
      continue
    }

    // ordered list
    if (/^\s*\d+\.\s+/.test(line)) {
      const items = []
      while (i < lines.length && /^\s*\d+\.\s+/.test(lines[i])) {
        items.push(lines[i].replace(/^\s*\d+\.\s+/, ''))
        i += 1
      }
      blocks.push(
        <ol key={`ol-${i}`}>
          {items.map((item, index) => (
            <li key={index}>{inline(item, `oli${i}-${index}`)}</li>
          ))}
        </ol>,
      )
      continue
    }

    // blockquote
    if (/^\s*>\s?/.test(line)) {
      const quoted = []
      while (i < lines.length && /^\s*>\s?/.test(lines[i])) {
        quoted.push(lines[i].replace(/^\s*>\s?/, ''))
        i += 1
      }
      blocks.push(
        <blockquote key={`bq-${i}`}>{inline(quoted.join(' '), `bq${i}`)}</blockquote>,
      )
      continue
    }

    // paragraph: consume until a blank line or a block starter
    const paragraph = []
    while (
      i < lines.length &&
      lines[i].trim() &&
      !/^(#{1,4})\s+/.test(lines[i]) &&
      !/^\s*[-*]\s+/.test(lines[i]) &&
      !/^\s*\d+\.\s+/.test(lines[i]) &&
      !/^\s*>\s?/.test(lines[i]) &&
      !isTableRow(lines[i])
    ) {
      paragraph.push(lines[i].trim())
      i += 1
    }
    blocks.push(<p key={`p-${i}`}>{inline(paragraph.join(' '), `p${i}`)}</p>)
  }

  return <div className={`prose ${className}`}>{blocks}</div>
}
