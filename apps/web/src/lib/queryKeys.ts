/** Cache keys that more than one module has to reload after a change. */
export const overviewKey = ['projects', 'overview'] as const
export const activityKey = ['activity'] as const
/** Goals, and with them their progress, which changes whenever tasks change. */
export const goalsKey = ['projects', 'goals'] as const
