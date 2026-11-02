import request from '@/utils/request'

export function getQuestionnaireList() {
  return request.get('/questionnaire/list')
}
