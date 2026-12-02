/** 各模块共享的展示映射与格式化函数 */

export const CONDITION_LABEL = { 1: '全新', 2: '几乎全新', 3: '有使用痕迹' }

export const PRODUCT_STATUS = { 1: '在售', 2: '已锁定', 3: '已售出', 4: '已下架' }
export const PRODUCT_STATUS_CLASS = {
    1: 'badge-success', 2: 'badge-warning', 3: 'badge-muted', 4: 'badge-muted'
}

export const ORDER_STATUS = { 0: '待支付', 1: '已支付', 2: '已发货', 3: '已完成', 4: '已取消' }
export const ORDER_STATUS_CLASS = {
    0: 'badge-warning', 1: 'badge-success', 2: 'badge', 3: 'badge-muted', 4: 'badge-muted'
}

export const fmtPrice = (p) => '¥' + Number(p || 0).toFixed(2)

/** 无封面图时，根据 id 生成稳定的暗色渐变占位，避免列表全是同一块灰 */
export function placeholderGradient(id) {
    const n = Number(id) || 0
    const hue = (n * 47) % 360
    return `linear-gradient(135deg, hsl(${hue}, 22%, 14%), hsl(${(hue + 40) % 360}, 18%, 9%))`
}
