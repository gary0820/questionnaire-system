/**
 * 名单导入：CSV 解析 + 流式读取。
 *
 * <p>为什么是 CSV 而不是直接读 xlsx：浏览器读 xlsx 要多引一个 SheetJS（体积大、
 * 老浏览器兼容性差），而 CSV 用 TextDecoder 就能流式读 —— 27 万行也不会把主线程卡死。
 * 代价是用户要把 Excel「另存为 → CSV UTF-8」，这个代价旧系统已经接受了。
 *
 * <p>列（固定 9 列）：
 * <pre>账号, 密码, 姓名, 角色码, 学校, 年级, 市, 区, 学校ID</pre>
 *
 * <p>为什么角色填「码」不填 id：{@code exam_role.id} 是自增，重建库就会变；
 * {@code code}（{@code student_primary}）是业务码，稳定、可读。后端按 code 换 id。
 *
 * <p>空密码 / 空单元格一律传空串。后端会把空串转 null：
 * 新建行密码为空用默认 123456，覆盖行空字段不清空库里已有值。
 */

/**
 * 清理导入文本：换行、制表符、全角空格等只可能来自 Excel 单元格格式，
 * 不能进入账号、角色码和机构字段，否则同一个学校ID会生成多个学校身份。
 */
function compactImportValue (value) {
  return String(value == null ? '' : value).replace(/[\s\u0085\u200B\uFEFF]+/g, '')
}

/** 姓名等展示文本保留普通空格，只去掉会把一行拆开的换行和控制字符。 */
function singleLineImportValue (value) {
  return String(value == null ? '' : value)
    .replace(/[\r\n\t\v\f\u0085\u2028\u2029]+/g, '')
    .trim()
}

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
    throw new Error('双引号未闭合；字段内换行必须放在双引号中，每行须完整填写一个人')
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
  // 九列全部固定；学校权限按学校ID匹配，缺列会失败关闭。
  if (parts.length !== 9) {
    throw new Error('应填写 9 列（账号、密码、姓名、角色码、学校、年级、市、区、学校ID）')
  }
  // 表头行直接跳过（按第一列中文名判断，用户自己写的表头也能认）
  const username = compactImportValue(parts[0])
  const roleCode = compactImportValue(parts[3])
  const schoolName = compactImportValue(parts[4])
  const grade = compactImportValue(parts[5])
  const city = compactImportValue(parts[6])
  const county = compactImportValue(parts[7])
  const schoolId = compactImportValue(parts[8])
  if (username === '账号') return null
  if (!username) throw new Error('账号不能为空')
  // 角色码不设默认值：补出来的码若不在字典里，后端会整批报失败，
  // 而写错的码会让人「看着正常、其实答不了卷」—— 必须当场点名报错。
  if (!roleCode) throw new Error('角色码不能为空，请填写角色编码（如 student_primary）')
  if (!schoolId) throw new Error('学校ID不能为空')
  return {
    lineNo,
    username,
    // 密码列只对新建行生效；已存在账号的密码列由后端忽略。
    password: singleLineImportValue(parts[1]),
    realName: singleLineImportValue(parts[2]),
    roleCode,
    schoolName,
    grade,
    city,
    // 注意字段名是 county（库里叫 county），CSV 里写「区」
    county,
    schoolId
  }
}

/** 解析账号与原始学校编码对应文件，编码始终保留为字符串。 */
export function parseSchoolIdImportLine (rawLine, lineNo) {
  const line = rawLine.trim()
  if (!line) return null
  const parts = splitCsvLine(line)
  if (parts.length !== 2) throw new Error('应填写两列：账号、学校ID')
  const username = compactImportValue(parts[0])
  const schoolId = compactImportValue(parts[1])
  if ((username === '账号' || username === 'username')
      && (schoolId === '学校ID' || schoolId === 'schoolId')) return null
  if (!username) throw new Error('账号不能为空')
  if (!schoolId) throw new Error('学校ID不能为空')
  if (username.length > 255) throw new Error('账号最长255字符')
  if (schoolId.length > 64) throw new Error('学校ID最长64字符')
  return { lineNo, username, schoolId }
}

/**
 * 按 CSV 规则切分完整记录；引号内换行属于字段内容，不在这里拆成两个人。
 * lineNo 使用记录起始的物理行号，便于用户回到 Excel 定位。
 */
function splitCsvRecords (text) {
  const records = []
  let start = 0
  let startLine = 1
  let physicalLine = 1
  let inQuotes = false
  for (let i = 0; i < text.length; i++) {
    const ch = text[i]
    if (ch === '"') {
      if (inQuotes && text[i + 1] === '"') {
        i++
      } else {
        inQuotes = !inQuotes
      }
    } else if (ch === '\n') {
      if (inQuotes) {
        physicalLine++
      } else {
        records.push({ text: text.slice(start, i), lineNo: startLine })
        start = i + 1
        startLine = physicalLine + 1
        physicalLine++
      }
    }
  }
  if (start < text.length) {
    records.push({ text: text.slice(start), lineNo: startLine })
  }
  return records
}

/** 全批校验通过才返回数据；报错只包含行号和格式原因，不回显密码。 */
export function parseExamineeImport (text) {
  const rows = []
  for (const record of splitCsvRecords(text)) {
    try {
      const row = parseExamineeImportLine(record.text, record.lineNo)
      if (row) rows.push(row)
    } catch (error) {
      throw new Error(`第 ${record.lineNo} 行：${error.message}`)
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
 * 不会把整个文件先解析成行数组堆在内存里。引号内的换行不会拆记录，
 * 后续由字段清理函数去掉，避免学校名称被写进换行。
 *
 * @param {Blob} file 待读文件（浏览器 File）
 * @param {(line: string, lineNo: number) => (void|Promise<void>)} onLine 逐记录回调，空行也会回调
 * @param {{chunkSize?: number, onProgress?: (bytesRead: number, total: number) => void}} [options]
 * @returns {Promise<number>} 读到的总行数（含空行）
 */
export async function readExamineeCsv (file, onLine, options = {}) {
  if (!file || !file.size) return 0
  const chunkSize = options.chunkSize || 4 * 1024 * 1024
  const onProgress = options.onProgress
  const state = {
    offset: 0,
    decoder: null,
    buffer: '',
    scanFrom: 0,
    inQuotes: false,
    nextLineNo: 1,
    physicalLines: 0
  }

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
    const line = state.nextLineNo === 1 ? rawLine.replace(/^\uFEFF/, '') : rawLine
    await onLine(line, state.nextLineNo)
    const lineBreaks = (rawLine.match(/\n/g) || []).length
    state.physicalLines += lineBreaks + 1
    state.nextLineNo += lineBreaks + 1
  }

  // 查找引号外的记录结束符。引号内换行作为字段内容保留，交给解析器清理。
  const drainBuffer = async () => {
    while (true) {
      let cut = -1
      for (let i = state.scanFrom; i < state.buffer.length; i++) {
        const ch = state.buffer[i]
        if (ch === '"') {
          if (state.inQuotes) {
            if (i + 1 >= state.buffer.length) {
              // 分块边界落在引号上，下一块到达后再判断是转义还是闭合。
              state.scanFrom = i
              return
            }
            if (state.buffer[i + 1] === '"') {
              i++
            } else {
              state.inQuotes = false
            }
          } else {
            state.inQuotes = true
          }
        } else if (ch === '\n' && !state.inQuotes) {
          cut = i
          break
        }
      }
      if (cut < 0) {
        state.scanFrom = state.buffer.length
        return
      }
      const line = state.buffer.slice(0, cut)
      state.buffer = state.buffer.slice(cut + 1)
      state.scanFrom = 0
      state.inQuotes = false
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
  return state.physicalLines
}
