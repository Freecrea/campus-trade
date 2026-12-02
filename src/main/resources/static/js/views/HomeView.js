import { reactive, h, onMounted } from 'vue'
import { api } from '../api.js'
import { CONDITION_LABEL, fmtPrice, placeholderGradient } from '../common.js'

export default {
    setup() {
        const state = reactive({
            categories: [],
            products: [],
            total: 0,
            loading: false,
            query: { pageNum: 1, pageSize: 12, categoryId: '', keyword: '', sort: 'new' }
        })

        const loadProducts = async () => {
            state.loading = true
            try {
                const res = await api.products(state.query)
                state.products = res.rows || []
                state.total = res.total || 0
            } catch (e) {
                window.appToast(e.message)
            } finally {
                state.loading = false
            }
        }

        const search = () => { state.query.pageNum = 1; loadProducts() }
        const prev = () => { if (state.query.pageNum > 1) { state.query.pageNum--; loadProducts() } }
        const next = () => {
            const maxPage = Math.ceil(state.total / state.query.pageSize)
            if (state.query.pageNum < maxPage) { state.query.pageNum++; loadProducts() }
        }
        const open = (id) => { location.hash = '#/product/' + id }

        onMounted(async () => {
            try {
                const res = await api.categories()
                state.categories = res.data || []
            } catch { /* 忽略，筛选仍可用 */ }
            loadProducts()
        })

        return { state, search, prev, next, open }
    },
    render() {
        const s = this.state
        const maxPage = Math.max(1, Math.ceil(s.total / s.query.pageSize))

        const productCard = (p) => h('div', { class: 'card', onClick: () => this.open(p.id) }, [
            h('div', { class: 'cover', style: p.coverUrl ? '' : { background: placeholderGradient(p.id) } },
                p.coverUrl ? h('img', { src: p.coverUrl, alt: p.title }) : '暂无图片'),
            h('div', { class: 'card-body' }, [
                h('div', { class: 'card-title', title: p.title }, p.title),
                h('div', { class: 'card-meta' }, [
                    h('span', { class: 'badge' }, CONDITION_LABEL[p.conditionLevel] || ''),
                    h('span', { class: 'card-price' }, fmtPrice(p.price))
                ])
            ])
        ])

        return h('div', [
            h('div', { class: 'filter-bar' }, [
                h('div', { class: 'field' }, [
                    h('label', '分类'),
                    h('select', {
                        class: 'select', value: s.query.categoryId,
                        onInput: (e) => { s.query.categoryId = e.target.value }
                    }, [
                        h('option', { value: '' }, '全部分类'),
                        ...s.categories.map(c => h('option', { value: c.id }, c.name))
                    ])
                ]),
                h('div', { class: 'field' }, [
                    h('label', '关键词'),
                    h('input', {
                        class: 'input', value: s.query.keyword, placeholder: '搜索商品标题',
                        onInput: (e) => { s.query.keyword = e.target.value },
                        onKeyup: (e) => { if (e.key === 'Enter') this.search() }
                    })
                ]),
                h('div', { class: 'field' }, [
                    h('label', '排序'),
                    h('select', {
                        class: 'select', value: s.query.sort,
                        onInput: (e) => { s.query.sort = e.target.value }
                    }, [
                        h('option', { value: 'new' }, '最新发布'),
                        h('option', { value: 'price_asc' }, '价格从低到高'),
                        h('option', { value: 'price_desc' }, '价格从高到低')
                    ])
                ]),
                h('button', { class: 'btn btn-primary', onClick: this.search }, '搜索')
            ]),

            s.products.length === 0
                ? h('div', { class: 'empty' }, [
                    h('div', { class: 'big' }, '∅'),
                    h('div', '暂无在售商品')
                ])
                : h('div', { class: 'grid' }, s.products.map(productCard)),

            s.products.length > 0 ? h('div', { class: 'pager' }, [
                h('button', { class: 'btn btn-ghost btn-sm', disabled: s.query.pageNum <= 1, onClick: this.prev }, '上一页'),
                h('span', `${s.query.pageNum} / ${maxPage}`),
                h('button', { class: 'btn btn-ghost btn-sm', disabled: s.query.pageNum >= maxPage, onClick: this.next }, '下一页')
            ]) : null
        ])
    }
}
