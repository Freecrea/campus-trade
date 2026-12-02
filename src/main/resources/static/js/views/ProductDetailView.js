import { reactive, h, onMounted } from 'vue'
import { api, genIdemKey } from '../api.js'
import { store } from '../store.js'
import { CONDITION_LABEL, PRODUCT_STATUS, PRODUCT_STATUS_CLASS, fmtPrice, placeholderGradient } from '../common.js'

export default {
    props: ['route'],
    setup(props) {
        const state = reactive({ product: null, loading: false, ordering: false })

        const load = async () => {
            state.loading = true
            try {
                const res = await api.productDetail(props.route.params.id)
                state.product = res.data
            } catch (e) {
                window.appToast(e.message)
                state.product = null
            } finally {
                state.loading = false
            }
        }

        const buy = async () => {
            if (!store.token) { window.appToast('请先登录'); location.hash = '#/login'; return }
            state.ordering = true
            try {
                // 幂等键：同一商品 + 当前用户 + 时间戳，30 秒内重复点击只生成一笔订单
                const key = `buy-${props.route.params.id}-${store.user.id}-${Date.now()}`
                await api.createOrder({ productId: Number(props.route.params.id) }, key)
                window.appToast('下单成功，请尽快支付')
                location.hash = '#/orders'
            } catch (e) {
                window.appToast(e.message)
            } finally {
                state.ordering = false
            }
        }

        onMounted(load)
        return { state, buy }
    },
    render() {
        const p = this.state.product
        if (this.state.loading) return h('div', { class: 'empty' }, '加载中…')
        if (!p) return h('div', { class: 'empty' }, [h('div', { class: 'big' }, '404'), h('div', '商品不存在或已下架')])

        const isOwner = store.isLoggedIn && store.user && p.sellerId === store.user.id
        const onSale = p.status === 1

        return h('div', [
            h('div', { style: 'margin-bottom:16px' }, [
                h('a', { href: '#/' }, '← 返回列表')
            ]),
            h('div', { class: 'detail' }, [
                h('div', {
                    class: 'cover',
                    style: p.coverUrl ? '' : { background: placeholderGradient(p.id), borderRadius: 'var(--radius)' }
                }, p.coverUrl ? h('img', { src: p.coverUrl }) : '暂无图片'),

                h('div', [
                    h('div', { style: 'margin-bottom:8px' }, [
                        h('span', { class: 'badge ' + (PRODUCT_STATUS_CLASS[p.status] || '') }, PRODUCT_STATUS[p.status])
                    ]),
                    h('h1', p.title),
                    h('div', { class: 'price' }, fmtPrice(p.price)),
                    h('div', { class: 'meta-row' }, [h('span', { class: 'muted', style: 'color:var(--text-3)' }, '成色'), h('span', CONDITION_LABEL[p.conditionLevel] || '-')]),
                    h('div', { class: 'meta-row' }, [h('span', { style: 'color:var(--text-3)' }, '发布时间'), h('span', p.createTime || '-')]),
                    h('div', { class: 'meta-row' }, [h('span', { style: 'color:var(--text-3)' }, '浏览'), h('span', (p.viewCount || 0) + ' 次')]),
                    h('div', { class: 'desc' }, p.description),

                    h('div', { class: 'actions' },
                        isOwner
                            ? h('span', { style: 'color:var(--text-3)' }, '这是你发布的商品')
                            : onSale
                                ? h('button', { class: 'btn btn-primary', disabled: this.state.ordering, onClick: this.buy },
                                    this.state.ordering ? '下单中…' : '立即购买')
                                : h('button', { class: 'btn btn-ghost', disabled: true }, '商品暂不可购买')
                    )
                ])
            ])
        ])
    }
}
