if (Integer.parseInt(vars.get('submit_attempt') ?: '0') > 0) return 0L
long minimum = Long.parseLong(props.getProperty('think_min_ms', '0'))
long range = Long.parseLong(props.getProperty('think_range_ms', '0'))
return minimum + (range > 0 ? (long) (Math.random() * (range + 1L)) : 0L)
