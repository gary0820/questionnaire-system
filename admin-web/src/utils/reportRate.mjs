/**
 * 首页完成率统一口径。
 *
 * 原始人数必须照实展示，但完成率是进度指标，最多只能到 100%：
 * 名单或缓存换代时分子分母可能短暂来自不同代次，不能把 120% 当成业务进度。
 * 非零但四舍五入不足 0.1% 时显示 `<0.1%`，避免用户误以为完全没人提交。
 */
export function completionRate (submitted, total) {
  const numerator = Number(submitted) || 0
  const denominator = Number(total) || 0
  if (denominator <= 0) return 0
  return Math.min(100, Math.round((numerator / denominator) * 1000) / 10)
}

export function completionRateText (submitted, total) {
  const rate = completionRate(submitted, total)
  if ((Number(submitted) || 0) > 0 && rate < 0.1) return '<0.1%'
  return rate + '%'
}
