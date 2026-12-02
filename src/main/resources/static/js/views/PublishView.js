import { reactive, h, onMounted } from 'vue'
import { api } from '../api.js'
import { CONDITION_LABEL } from '../common.js'

export default {
    setup() {
        const state = reactive({
            categories: [],
            loading: false,
            form: { title: '', description: '', price: '', categoryId: '', conditionLevel: 2, coverUrl: '' }
        })

        const submit = async () => {
            const f = state.form
            if (!f.title || !f.description || !f.price || !f.categoryId) {
                window.appToast('请填写完整信息')
                return
            }
            state.loading = true
            try {
                const res = await api.publish({
                    title: f.title,
                    description: f.description,
                    price: Number(f.price),
                    categoryId: Number(f.categoryId),
                    conditionLevel: Number(f.conditionLevel),
                    coverUrl: f.coverUrl || null
                })
                window.appToast('发布成功')
                location.hash = '#/product/' + res.productId
            } catch (e) {
                window.appToast(e.message)
            } finally {
                state.loading = false
            }
        }

        onMounted(async () => {
            try {
                const res = await api.categories()
                state.categories = res.data || []
                if (state.categories.length) state.form.categoryId = state.categories[0].id
            } catch { /* ignore */ }
        })

        return { state, submit }
    },
    render() {
        const f = this.state.form
        const input = (label, key, type = 'text', placeholder = '', extra = {}) =>
            h('div', { class: 'field' }, [
                h('label', label),
                h('input', {
                    class: 'input', type, value: f[key], placeholder,
                    onInput: (e) => { f[key] = e.target.value }, ...extra
                })
            ])

        return h('div', { class: 'form-card wide' }, [
            h('h2', '发布商品'),
            h('div', { class: 'sub' }, '填写商品信息，发布后其他同学即可在首页看到'),

            input('商品标题', 'title', 'text', '简明描述，最多 80 字'),
            h('div', { class: 'field' }, [
                h('label', '商品描述'),
                h('textarea', {
                    class: 'textarea', value: f.description, placeholder: '成色、使用情况、交易方式等',
                    onInput: (e) => { f.description = e.target.value }
                })
            ]),

            h('div', { style: 'display:grid;grid-template-columns:1fr 1fr;gap:14px' }, [
                h('div', { class: 'field' }, [
                    h('label', '价格（元）'),
                    h('input', {
                        class: 'input', type: 'number', min: '0.01', step: '0.01', value: f.price, placeholder: '0.00',
                        onInput: (e) => { f.price = e.target.value }
                    })
                ]),
                h('div', { class: 'field' }, [
                    h('label', '分类'),
                    h('select', {
                        class: 'select', value: f.categoryId,
                        onInput: (e) => { f.categoryId = e.target.value }
                    }, this.state.categories.map(c => h('option', { value: c.id }, c.name)))
                ])
            ]),

            h('div', { class: 'field' }, [
                h('label', '成色'),
                h('div', { style: 'display:flex;gap:10px' }, [1, 2, 3].map(v =>
                    h('label', { style: 'display:flex;align-items:center;gap:6px;cursor:pointer;color:var(--text-2)' }, [
                        h('input', {
                            type: 'radio', name: 'condition', value: v, checked: Number(f.conditionLevel) === v,
                            onChange: () => { f.conditionLevel = v }
                        }),
                        CONDITION_LABEL[v]
                    ])
                ))
            ]),

            h('div', { class: 'field' }, [
                h('label', '封面图 URL（可选）'),
                h('input', {
                    class: 'input', value: f.coverUrl, placeholder: 'https://... （暂未支持上传，可留空）',
                    onInput: (e) => { f.coverUrl = e.target.value }
                }),
                h('div', { class: 'hint' }, '图片上传功能尚未实现，可先粘贴外链或留空，留空会显示占位图')
            ]),

            h('button', {
                class: 'btn btn-primary btn-block', disabled: this.state.loading, onClick: this.submit
            }, this.state.loading ? '发布中…' : '发 布')
        ])
    }
}
