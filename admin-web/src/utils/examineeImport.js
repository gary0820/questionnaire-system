/**
 * 名单导入：CSV 解析 + 流式读取。
 *
 * <p>为什么是 CSV 而不是直接读 xlsx：浏览器读 xlsx 要多引一个 SheetJS（体积大、
 * 老浏览器兼容性差），而 CSV 用 TextDecoder 就能流式读 —— 27 万行也不会把主线程卡死。
 * 代价是用户要把 Excel「另存为 → CSV UTF-8」，这个代价旧系统已经接受了。
 *
 * <p>列（6~9 列，后三列可省略）：
 * <pre>账号, 密码, 姓名, 角色码, 学校, 年级, [市], [区], [学校ID]</pre>
 *
 * <p>为什么角色填「码」不填 id：{@code exam_role.id} 是自增，重建库就会变；
 * {@code code}（{@code student_primary}）是业务码，稳定、可读。后端按 code 换 id。
 *
 * <p>空密码 / 空单元格一律传空串。后端会把空串转 null：
 * 新建行密码为空用默认 123456，覆盖行空字段不清空库里已有值。
 */

/** 单行 CSV：支持引号字段和双引号转义，拒绝无法确定字段边界的输入。 */
function splitCsvLine (line) {
  const fields = []
  let value = ''
  let inQuotes = false
  let closedQuote = false
  for (let i = 0; i < line.length; i++) {
    const ch = line[i]
    if (inQuotes) {
      if (ch === '"') {
        if (line[i + 1] === '"') {
          value += '"'
          i++
        } else {
          inQuotes = false
          closedQuote = true
        }
      } else {
        value += ch
      }
    } else if (ch === ',') {
      fields.push(value.trim())
      value = ''
      closedQuote = false
    } else if (closedQuote) {
      if (ch !== ' ' && ch !== '\t') {
        throw new Error('双引号闭合后只能接逗号或行尾；字段内的双引号请写成两个双引号')
      }
    } else if (ch === '"') {
      if (value.trim() !== '') {
        throw new Error('双引号必须包裹整个字段；字段内的双引号请写成两个双引号')
      }
      value = ''
      inQuotes = true
    } else {
      value += ch
    }
  }
  if (inQuotes) {
    throw new Error('双引号未闭合；每行须完整填写一个人，不支持字段内换行')
  }
  fields.push(value.trim())
  return fields
}

/**
 * 解析单行。空行与表头返回 null；格式错误抛出「不带行号」的 Error，由调用方补行号。
 *
 * <p>拆出来是为了流式导入：大文件按块读、逐行喂，行号由读取侧维护；
 * 与 parseExamineeImport 共用同一套字段规则，两条路径的报错口径不会漂移。
 *
 * @param {string} rawLine 一行原始文本
 * @param {number} [lineNo] 行号（表头算第 1 行），回传给后端做失败定位
 */
export function parseExamineeImportLine (rawLine, lineNo) {
  const line = rawLine.trim()
  if (!line) return null
  const parts = splitCsvLine(line)
  // 前六列固定，市/区/学校ID可省略；不静默丢弃多余列。
  if (parts.length < 6 || parts.length > 9) {
    throw new Error('应填写 6 至 9 列（账号、密码、姓名、角色码、学校、年级，市/区/学校ID可省略）')
  }
  // 表头行直接跳过（按第一列中文名判断，用户自己写的表头也能认）
  if (parts[0] === '账号') return null
  if (!parts[0]) throw new Error('账号不能为空')
  // 角色码不设默认值：补出来的码若不在字典里，后端会整批报失败，
  // 而写错的码会让人「看着正常、其实答不了卷」—— 必须当场点名报错。
  if (!parts[3]) throw new Error('角色码不能为空，请填写角色编码（如 student_primary）')
  return {
    lineNo,
    username: parts[0],
    // 密码列只对新建行生效；已存在账号的密码列由后端忽略。
    password: parts[1],
    realName: parts[2],
    roleCode: parts[3],
    schoolName: parts[4],
    grade: parts[5],
    city: parts[6] || '',
    // 注意字段名是 county（库里叫 county），CSV 里写「区」
    county: parts[7] || '',
    schoolId: parts[8] || ''
  }
}

/** 解析账号与原始学校编码对应文件，编码始终保留为字符串。 */
export function parseSchoolIdImportLine (rawLine, lineNo) {
  const line = rawLine.trim()
  if (!line) return null
  const parts = splitCsvLine(line)
  if (parts.length !== 2) throw new Error('应填写两列：账号、学校ID')
  if ((parts[0] === '账号' || parts[0] === 'username')
      && (parts[1] === '学校ID' || parts[1] === 'schoolId')) return null
  if (!parts[0]) throw new Error('账号不能为空')
  if (!parts[1]) throw new Error('学校ID不能为空')
  if (parts[0].length > 255) throw new Error('账号最长255字符')
  if (parts[1].length > 64) throw new Error('学校ID最长64字符')
  return { lineNo, username: parts[0], schoolId: parts[1] }
}

/** 全批校验通过才返回数据；报错只包含行号和格式原因，不回显密码。 */
export function parseExamineeImport (text) {
  const rows = []
  const lines = text.split('\n')
  for (let index = 0; index < lines.length; index++) {
    try {
      const row = parseExamineeImportLine(lines[index], index + 1)
      if (row) rows.push(row)
    } catch (error) {
      throw new Error(`第 ${index + 1} 行：${error.message}`)
    }
  }
  return rows
}

/** 用首块探测编码：严格 UTF-8 解不开就按 GB18030（Excel 在中文 Windows 导出 CSV 的常见编码）。 */
function pickDecoder (firstChunk) {
  try {
    new TextDecoder('utf-8', { fatal: true }).decode(firstChunk, { stream: true })
    return new TextDecoder('utf-8', { fatal: true })
  } catch (e) {
    return new TextDecoder('gb18030')
  }
}

/**
 * 流式读取 CSV：按 chunkSize 分块读取、增量解码、逐行回调。
 *
 * <p>为什么需要它：把 200MB 文件读成一个字符串再一次性解析，主线程会被判「无响应」。
 * 这里内存只压在当前块上，块与块之间让出事件循环。
 *
 * <p>两个容易踩的细节：
 * 1. 多字节字符可能被分块边界切断 —— 用 TextDecoder 的 stream: true 跨块续接，
 *    最后再 decode() 收尾，不能对每块独立 decode；
 * 2. 首行可能带 UTF-8 BOM —— 行号 1 去掉，否则表头会变成一个叫「账号」的人。
 *
 * <p>onLine 会被 await：调用方在回调里攒批、发请求时，读取自然形成背压，
 * 不会把整个文件先解析成行数组堆在内存里。
 *
 * @param {Blob} file 待读文件（浏览器 File）
 * @param {(line: string, lineNo: number) => (void|Promise<void>)} onLine 逐行回调，空行也会回调
 * @param {{chunkSize?: number, onProgress?: (bytesRead: number, total: number) => void}} [options]
 * @returns {Promise<number>} 读到的总行数（含空行）
 */
export async function readExamineeCsv (file, onLine, options = {}) {
  if (!file || !file.size) return 0
  const chunkSize = options.chunkSize || 4 * 1024 * 1024
  const onProgress = options.onProgress
  const state = { offset: 0, decoder: null, buffer: '', lineNo: 0 }

  // 浏览器原生报错是英文的，对考务老师没有可操作性；统一换成「怎么修」。
  const ENCODING_ERROR = '文件编码无法解析（不是合法的 UTF-8 / GBK 文本），请用 Excel「另存为 → CSV UTF-8」后重试'
  const decodeChunk = (bytes) => {
    try {
      return state.decoder.decode(bytes, { stream: true })
    } catch (e) {
      throw new Error(ENCODING_ERROR)
    }
  }
  const decodeTail = () => {
    try {
      return state.decoder.decode()
    } catch (e) {
      throw new Error(ENCODING_ERROR)
    }
  }

  const emit = async (rawLine) => {
    state.lineNo += 1
    const line = state.lineNo === 1 ? rawLine.replace(/^\uFEFF/, '') : rawLine
    await onLine(line, state.lineNo)
  }

  // 把 buffer 里所有以 \n 结尾的完整行喂给 onLine。先移除、再回调：
  // 回调失败时这一行已被消费，重试不会重复喂同一行。
  const drainBuffer = async () => {
    let cut
    while ((cut = state.buffer.indexOf('\n')) >= 0) {
      const line = state.buffer.slice(0, cut)
      state.buffer = state.buffer.slice(cut + 1)
      await emit(line)
    }
  }

  while (state.offset < file.size) {
    const offset = state.offset
    const bytes = new Uint8Array(await file.slice(offset, offset + chunkSize).arrayBuffer())
    if (!state.decoder) state.decoder = pickDecoder(bytes)
    const decoded = decodeChunk(bytes)
    // 解码成功后才推进 offset：读块/解码失败时下次仍从同一块重试。
    state.offset = Math.min(file.size, offset + bytes.length)
    state.buffer += decoded
    await drainBuffer()
    if (onProgress) onProgress(state.offset, file.size)
    // 让出主线程：解析 4MB 是毫秒级，但连续几百个块不能一直占着事件循环
    await new Promise((resolve) => setTimeout(resolve, 0))
  }

  state.buffer += decodeTail()
  if (state.buffer) {
    const line = state.buffer
    state.buffer = ''
    await emit(line)
  }
  return state.lineNo
}
