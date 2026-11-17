String stage = Parameters.trim()
int attempt = Integer.parseInt(vars.get(stage + '_attempt') ?: '0')
if (attempt == 0) return 0L
long base = Math.min(15000L, 1000L * (1L << Math.min(attempt - 1, 4)))
long retryAfter = Long.parseLong(vars.get(stage + '_retry_after_ms') ?: '0')
long delay = Math.min(15000L, Math.max(base, retryAfter))
return Math.round(delay * (1.0d + Math.random() * 0.5d))
