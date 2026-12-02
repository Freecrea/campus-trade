import { createApp, reactive, h, onMounted } from 'vue'
import { store } from './store.js'
import { api } from './api.js'
import AuthView from './views/AuthView.js'
import HomeView from './views/HomeView.js'
import ProductDetailView from './views/ProductDetailView.js'
import PublishView from './views/PublishView.js'
import OrdersView from './views/OrdersView.js'

/* ---------------- 路由定义 ---------------- */
const routes = [
    { name: 'home',    match: (p) => p === '/' || p === '',              pub: true },
    { name: 'auth',    match: (p) => p === '/login',                      pub: true },
    { name: 'product', match: (p) => /^\/product\/\d+$/.test(p),          pub: true,
      param: (p) => p.split('/')[2] },
    { name: 'publish', match: (p) => p === '/publish' },
    { name: 'orders',  match: (p) => p === '/orders' }
]

const route = reactive({ name: 'home', params: {} })

function resolve() {
    const hash = location.hash.replace(/^#/, '') || '/'
    const path = hash.split('?')[0]
    for (const r of routes) {
        if (r.match(path)) {
            if (!r.pub && !store.token) { location.hash = '#/login'; return }
            route.name = r.name
            route.params = r.param ? { id: r.param(path) } : {}
            window.scrollTo(0, 0)
            return
        }
    }
    location.hash = '#/'
}

/* ---------------- 全局 Toast ---------------- */
const toastState = reactive({ msg: '', show: false })
let toastTimer = null
window.appToast = function (msg) {
    toastState.msg = msg
    toastState.show = true
    clearTimeout(toastTimer)
    toastTimer = setTimeout(() => { toastState.show = false }, 2200)
}

/* ---------------- 顶部导航 ---------------- */
const Nav = {
    setup() {
        const logout = async () => {
            try { await api.logout() } catch { /* 忽略 */ }
            store.logout()
            location.hash = '#/login'
        }
        return { store, logout }
    },
    render() {
        const links = [
            { to: '#/', label: '首页', name: 'home' },
            { to: '#/publish', label: '发布', name: 'publish' },
            { to: '#/orders', label: '我的订单', name: 'orders' }
        ]
        return h('header', { class: 'nav' }, [
            h('div', { class: 'nav-inner container' }, [
                h('a', { class: 'brand', href: '#/' }, 'CampusTrade'),
                h('nav', { class: 'nav-links' }, links.map(l =>
                    h('a', {
                        href: l.to,
                        class: route.name === l.name ? 'router-active' : ''
                    }, l.label)
                )),
                h('div', { class: 'nav-user' },
                    store.isLoggedIn
                        ? [
                            h('span', { class: 'muted' }, store.user && store.user.nickName),
                            h('button', { class: 'btn btn-ghost btn-sm', onClick: this.logout }, '退出')
                        ]
                        : h('a', { class: 'btn btn-primary btn-sm', href: '#/login' }, '登录')
                )
            ])
        ])
    }
}

/* ---------------- 根组件 ---------------- */
const components = {
    home: HomeView,
    auth: AuthView,
    product: ProductDetailView,
    publish: PublishView,
    orders: OrdersView
}

const App = {
    setup() {
        onMounted(resolve)
        window.addEventListener('hashchange', resolve)
        return { route, toastState }
    },
    render() {
        const Comp = components[route.name] || HomeView
        const viewKey = route.name + JSON.stringify(route.params)
        return h('div', { class: 'app' }, [
            h(Nav, { key: 'nav' }),
            h('main', { class: 'container' }, [
                h(Comp, { key: viewKey, route })
            ]),
            toastState.show ? h('div', { class: 'toast' }, toastState.msg) : null
        ])
    }
}

createApp(App).mount('#app')
