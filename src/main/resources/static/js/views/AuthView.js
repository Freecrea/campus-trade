import { reactive, h } from 'vue'
import { api } from '../api.js'
import { store } from '../store.js'

export default {
    setup() {
        const state = reactive({
            mode: 'login',           // login | register
            username: '', password: '', nickName: '',
            loading: false
        })

        const submit = async () => {
            state.loading = true
            try {
                if (state.mode === 'login') {
                    const res = await api.login({ username: state.username, password: state.password })
                    store.setLogin(res.token, res.user)
                    window.appToast('登录成功')
                    location.hash = '#/'
                } else {
                    await api.register({
                        username: state.username,
                        password: state.password,
                        nickName: state.nickName
                    })
                    window.appToast('注册成功，请登录')
                    state.mode = 'login'
                }
            } catch (e) {
                window.appToast(e.message)
            } finally {
                state.loading = false
            }
        }

        return { state, submit }
    },
    render() {
        const s = this.state
        const field = (label, key, type = 'text', placeholder = '') =>
            h('div', { class: 'field' }, [
                h('label', label),
                h('input', {
                    class: 'input', type, value: s[key], placeholder,
                    onInput: (e) => { s[key] = e.target.value },
                    onKeyup: (e) => { if (e.key === 'Enter') this.submit() }
                })
            ])

        return h('div', { class: 'form-card' }, [
            h('h2', s.mode === 'login' ? '登录' : '注册'),
            h('div', { class: 'sub' }, 'CampusTrade · 校园二手交易'),

            h('div', { class: 'tabs' }, [
                h('button', { class: s.mode === 'login' ? 'active' : '', onClick: () => { s.mode = 'login' } }, '登录'),
                h('button', { class: s.mode === 'register' ? 'active' : '', onClick: () => { s.mode = 'register' } }, '注册')
            ]),

            field('用户名', 'username', 'text', '4-32 位'),
            s.mode === 'register' ? field('昵称', 'nickName', 'text', '最多 32 位') : null,
            field('密码', 'password', 'password', s.mode === 'register' ? '6-32 位' : ''),

            h('button', {
                class: 'btn btn-primary btn-block', disabled: s.loading, onClick: this.submit
            }, s.loading ? '处理中…' : (s.mode === 'login' ? '登 录' : '注 册')),

            h('div', { style: 'text-align:center;margin-top:18px' }, [
                h('span', { style: 'color:var(--text-3);font-size:12.5px' },
                    s.mode === 'login' ? '还没有账号？' : '已有账号？'),
                h('a', {
                    href: '#', style: 'margin-left:4px',
                    onClick: (e) => { e.preventDefault(); s.mode = s.mode === 'login' ? 'register' : 'login' }
                }, s.mode === 'login' ? '去注册' : '去登录')
            ])
        ])
    }
}
