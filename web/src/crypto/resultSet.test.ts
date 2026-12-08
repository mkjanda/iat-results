import { describe, expect, it } from 'vitest'

import { parseResultSetXml } from './resultSet'

describe('parseResultSetXml', () => {
  it('reads survey answers and trials from a ResultSet document', () => {
    const parsed = parseResultSetXml(`<?xml version="1.0" encoding="utf-8"?>
      <ResultSet>
        <SurveyResult SurveyName="Before">
          <Answer>yes</Answer>
          <Answer>Unanswered</Answer>
        </SurveyResult>
        <IATResult NumElements="1">
          <Fragment>
            <BlockNum>3</BlockNum>
            <ItemNum>2</ItemNum>
            <ResponseTime>450</ResponseTime>
            <PresentationNum>1</PresentationNum>
            <Error>false</Error>
          </Fragment>
        </IATResult>
      </ResultSet>`)

    expect(parsed.surveys).toEqual([{ surveyName: 'Before', answers: ['yes', 'Unanswered'] }])
    expect(parsed.numElements).toBe(1)
    expect(parsed.trials[0]).toMatchObject({
      blockNum: 3,
      itemNum: 2,
      responseTime: 450,
      presentationNum: 1,
      error: false,
    })
  })
})
