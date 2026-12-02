import { reactive } from 'vue'

const TOKEN_KEY = 'campus_token'
const USER_KEY = 'campus_user'

/** 全局登录态：token 存 localStorage，刷新页面不丢登录 */
export const store = reactive({
    token: localStorage.getItem(TOKEN_KEY) || '',
    user: safeParse(localStorage.getItem(USER_KEY)),

    setLogin(token, user) {
        this.token = token
        this.user = user
        localStorage.setItem(TOKEN_KEY, token)
        localStorage.setItem(USER_KEY, JSON.stringify(user))
    },

    logout() {
        this.token = ''
        this.user = null
        localStorage.removeItem(TOKEN_KEY)
        localStorage.removeItem(USER_KEY)
    },

    get isLoggedIn() {
        return !!this.token
    }
})

function safeParse(str) {
    if (!str) return null
    try { return JSON.parse(str) } catch { return null }
}
