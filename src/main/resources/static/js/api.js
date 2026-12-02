import { store } from './store.js'

/**
 * 统一请求封装：
 *  - 自动注入 Authorization 头（token）
 *  - 自动解析 {code, msg, data}，code !== 200 视为失败并抛出 msg
 *  - 401 自动清登录态并跳登录页
 *  - 下单接口可传 idempotencyKey 做幂等
 */
async function request(path, { method = 'GET', body, headers = {}, idempotencyKey } = {}) {
    const h = { 'Content-Type': 'application/json', ...headers }
    if (store.token) h['Authorization'] = store.token
    if (idempotencyKey) h['Idempotency-Key'] = idempotencyKey

    const res = await fetch(path, {
        method,
        headers: h,
        body: body ? JSON.stringify(body) : undefined
    })

    let data = null
    try { data = await res.json() } catch { /* 无响应体 */ }

    if (res.status === 401) {
        store.logout()
        location.hash = '#/login'
        throw new Error((data && data.msg) || '未登录或登录已过期')
    }
    if (!res.ok || (data && typeof data.code !== 'undefined' && data.code !== 200)) {
        throw new Error((data && data.msg) || `请求失败（${res.status}）`)
    }
    return data
}

const qs = (params) => {
    const usp = new URLSearchParams()
    Object.entries(params).forEach(([k, v]) => {
        if (v !== undefined && v !== null && v !== '') usp.append(k, v)
    })
    return usp.toString()
}

export const api = {
    // 认证
    register: (body) => request('/api/auth/register', { method: 'POST', body }),
    login: (body) => request('/api/auth/login', { method: 'POST', body }),
    me: () => request('/api/auth/me'),
    logout: () => request('/api/auth/logout', { method: 'POST' }),

    // 分类
    categories: () => request('/api/categories'),

    // 商品
    products: (params) => request('/api/products?' + qs(params)),
    productDetail: (id) => request('/api/products/' + id),
    publish: (body) => request('/api/products', { method: 'POST', body }),

    // 订单
    createOrder: (body, idempotencyKey) =>
        request('/api/orders', { method: 'POST', body, idempotencyKey }),
    orders: (params) => request('/api/orders?' + qs(params)),
    orderDetail: (orderNo) => request('/api/orders/' + orderNo),
    pay: (orderNo) => request(`/api/orders/${orderNo}/pay`, { method: 'POST' }),
    cancel: (orderNo) => request(`/api/orders/${orderNo}/cancel`, { method: 'POST' }),
    ship: (orderNo) => request(`/api/orders/${orderNo}/ship`, { method: 'POST' }),
    confirm: (orderNo) => request(`/api/orders/${orderNo}/confirm`, { method: 'POST' })
}

/** 生成幂等键：优先用 crypto.randomUUID，老浏览器降级 */
export function genIdemKey() {
    if (window.crypto && typeof window.crypto.randomUUID === 'function') {
        return window.crypto.randomUUID()
    }
    return 'idem-' + Date.now() + '-' + Math.random().toString(36).slice(2, 10)
}
