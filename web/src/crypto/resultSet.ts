import { childElements, childText, parseXml } from './xml'

export interface Trial {
  blockNum: number
  itemNum: number
  responseTime: number
  presentationNum: number
  error: boolean
}

export interface SurveyAnswers {
  surveyName: string
  answers: string[]
}

/** Plaintext `ResultSet` document stored inside the AES-GCM ciphertext. */
export interface ResultSet {
  surveys: SurveyAnswers[]
  trials: Trial[]
  numElements: number | null
}

export function parseResultSetXml(xml: string): ResultSet {
  const root = parseXml(xml)
  const resultSet = root.name === 'ResultSet' ? root : childElements(root, 'ResultSet')[0]
  if (!resultSet) throw new Error('Decrypted payload is not a ResultSet')

  const surveys = childElements(resultSet, 'SurveyResult').map((survey, index) => ({
    surveyName: survey.attributes.SurveyName?.trim() || `Survey ${index + 1}`,
    answers: childElements(survey, 'Answer').map((answer) => answer.text),
  }))

  const iat = childElements(resultSet, 'IATResult')[0]
  if (!iat) throw new Error('Decrypted payload has no IATResult')
  const numRaw = iat.attributes.NumElements
  const numElements = numRaw != null && numRaw !== '' ? Number(numRaw) : null

  const trials = childElements(iat, 'Fragment').map((fragment) => ({
    blockNum: requiredInt(childText(fragment, 'BlockNum'), 'BlockNum'),
    itemNum: requiredInt(childText(fragment, 'ItemNum'), 'ItemNum'),
    responseTime: requiredInt(childText(fragment, 'ResponseTime'), 'ResponseTime'),
    presentationNum: requiredInt(childText(fragment, 'PresentationNum'), 'PresentationNum'),
    error: /^true$/i.test(childText(fragment, 'Error').trim()),
  }))

  return {
    surveys,
    trials,
    numElements: Number.isFinite(numElements) ? numElements : null,
  }
}

function requiredInt(value: string, name: string): number {
  if (!/^-?\d+$/.test(value.trim())) throw new Error(`IATResult ${name} is not an integer`)
  return Number(value)
}
