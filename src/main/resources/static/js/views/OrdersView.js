import { reactive, h, onMounted } from 'vue'
import { api } from '../api.js'
import { ORDER_STATUS, ORDER_STATUS_CLASS, fmtPrice } from '../common.js'

export default {
    setup() {
        const state = reactive({ role: 'buyer', list: [], total: 0, page: 1, pageSize: 10, loading: false })

        const load = async () => {
            state.loading = true
            try {
                const res = await api.orders({
                    pageNum: state.page, pageSize: state.pageSize, role: state.role
                })
                state.list = res.rows || []
                state.total = res.total || 0
            } catch (e) {
                window.appToast(e.message)
            } finally {
                state.loading = false
            }
        }

        const switchRole = (role) => { state.role = role; state.page = 1; load() }
        const prev = () => { if (state.page > 1) { state.page--; load() } }
        const next = () => {
            const max = Math.ceil(state.total / state.pageSize)
            if (state.page < max) { state.page++; load() }
        }

        const doAction = async (fn, no, okMsg) => {
            try {
                await fn(no)
                window.appToast(okMsg)
                load()
            } catch (e) {
                window.appToast(e.message)
            }
        }

        onMounted(load)
        return { state, switchRole, prev, next, doAction }
    },
    render() {
        const s = this.state
        const maxPage = Math.max(1, Math.ceil(s.total / s.pageSize))

        const actions = (o) => {
            const btns = []
            if (s.role === 'buyer') {
                if (o.status === 0) {
                    btns.push(h('button', { class: 'btn btn-primary btn-sm', onClick: () => this.doAction(api.pay, o.orderNo, '支付成功') }, '去支付'))
                    btns.push(h('button', { class: 'btn btn-ghost btn-sm', onClick: () => this.doAction(api.cancel, o.orderNo, '已取消') }, '取消订单'))
                }
                if (o.status === 2) {
                    btns.push(h('button', { class: 'btn btn-primary btn-sm', onClick: () => this.doAction(api.confirm, o.orderNo, '交易完成') }, '确认收货'))
                }
            } else {
                if (o.status === 1) {
                    btns.push(h('button', { class: 'btn btn-primary btn-sm', onClick: () => this.doAction(api.ship, o.orderNo, '已发货') }, '发货'))
                }
            }
            return btns
        }

        const item = (o) => h('div', { class: 'order-item' }, [
            h('div', { class: 'top' }, [
                h('div', [
                    h('span', { class: 'order-no' }, '订单号：' + o.orderNo),
                    h('span', { style: 'margin-left:12px' }, [
                        h('span', { class: 'badge ' + (ORDER_STATUS_CLASS[o.status] || '') }, ORDER_STATUS[o.status])
                    ])
                ]),
                h('span', { class: 'amount' }, fmtPrice(o.amount))
            ]),
            h('div', { style: 'color:var(--text-3);font-size:12.5px' }, [
                '商品 ID：' + o.productId + '　·　' + (o.createTime || '-')
            ]),
            h('div', { class: 'foot' }, [
                h('a', { href: '#/product/' + o.productId, style: 'font-size:12.5px' }, '查看商品 →'),
                h('div', { class: 'ops' }, actions(o))
            ])
        ])

        return h('div', [
            h('div', { class: 'section-title' }, [
                h('span', '我的订单'),
                h('div', { class: 'tabs', style: 'margin:0;width:auto;display:inline-flex' }, [
                    h('button', { class: s.role === 'buyer' ? 'active' : '', onClick: () => this.switchRole('buyer') }, '我买到的'),
                    h('button', { class: s.role === 'seller' ? 'active' : '', onClick: () => this.switchRole('seller') }, '我卖出的')
                ])
            ]),

            s.list.length === 0
                ? h('div', { class: 'empty' }, [h('div', { class: 'big' }, '∅'), h('div', '暂无订单')])
                : s.list.map(item),

            s.list.length > 0 ? h('div', { class: 'pager' }, [
                h('button', { class: 'btn btn-ghost btn-sm', disabled: s.page <= 1, onClick: this.prev }, '上一页'),
                h('span', `${s.page} / ${maxPage}`),
                h('button', { class: 'btn btn-ghost btn-sm', disabled: s.page >= maxPage, onClick: this.next }, '下一页')
            ]) : null
        ])
    }
}
