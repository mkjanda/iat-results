export interface XmlElement {
  name: string
  attributes: Record<string, string>
  children: XmlElement[]
  text: string
}

export function parseXml(source: string): XmlElement {
  const input = source.replace(/^\uFEFF/, '')
  let index = 0

  const skipMisc = () => {
    while (index < input.length) {
      if (input.startsWith('<?', index)) {
        const end = input.indexOf('?>', index)
        if (end < 0) throw new Error('Invalid XML declaration')
        index = end + 2
      } else if (input.startsWith('<!--', index)) {
        const end = input.indexOf('-->', index)
        if (end < 0) throw new Error('Unclosed XML comment')
        index = end + 3
      } else if (/\s/.test(input[index] ?? '')) {
        index++
      } else {
        break
      }
    }
  }

  const parseElement = (): XmlElement => {
    skipMisc()
    if (input[index] !== '<') throw new Error('Decrypted payload is not XML')
    index++
    const nameStart = index
    while (index < input.length && !/[\s>/]/.test(input[index] ?? '')) index++
    const name = localName(input.slice(nameStart, index))
    const attributes: Record<string, string> = {}
    while (index < input.length) {
      while (/\s/.test(input[index] ?? '')) index++
      if (input.startsWith('/>', index)) {
        index += 2
        return { name, attributes, children: [], text: '' }
      }
      if (input[index] === '>') {
        index++
        break
      }
      const attrStart = index
      while (index < input.length && input[index] !== '=') index++
      const attrName = localName(input.slice(attrStart, index).trim())
      index++
      while (/\s/.test(input[index] ?? '')) index++
      const quote = input[index]
      if (quote !== '"' && quote !== "'") throw new Error('Invalid XML attribute')
      index++
      const valueStart = index
      while (index < input.length && input[index] !== quote) index++
      attributes[attrName] = decodeEntities(input.slice(valueStart, index))
      index++
    }

    const children: XmlElement[] = []
    let text = ''
    while (index < input.length) {
      if (input.startsWith('</', index)) {
        const close = input.indexOf('>', index)
        if (close < 0) throw new Error(`Unclosed element ${name}`)
        index = close + 1
        return { name, attributes, children, text: decodeEntities(text).trim() }
      }
      if (input[index] === '<' && !input.startsWith('<!--', index) && !input.startsWith('<?', index)) {
        children.push(parseElement())
        continue
      }
      if (input.startsWith('<!--', index) || input.startsWith('<?', index)) {
        skipMisc()
        continue
      }
      const next = input.indexOf('<', index)
      if (next < 0) throw new Error(`Unclosed element ${name}`)
      text += input.slice(index, next)
      index = next
    }
    throw new Error(`Unclosed element ${name}`)
  }

  return parseElement()
}

export function childElements(element: XmlElement, name: string): XmlElement[] {
  return element.children.filter((child) => child.name === name)
}

export function childText(element: XmlElement, name: string): string {
  return childElements(element, name)[0]?.text ?? ''
}

function localName(raw: string): string {
  const colon = raw.lastIndexOf(':')
  return colon < 0 ? raw : raw.slice(colon + 1)
}

function decodeEntities(value: string): string {
  return value
    .replace(/&lt;/g, '<')
    .replace(/&gt;/g, '>')
    .replace(/&quot;/g, '"')
    .replace(/&apos;/g, "'")
    .replace(/&amp;/g, '&')
}
