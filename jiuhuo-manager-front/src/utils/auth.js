import Cookies from 'js-cookie'

const tokenKey = 'JiuHuo-Token'
export function getToken() {
  return Cookies.get(tokenKey)
}

export function setToken(token) {
  return Cookies.set(tokenKey, token)
}

export function removeToken() {
  return Cookies.remove(tokenKey)
}

export function setCookie(key, value) {
  return Cookies.set(key, value)
}

export function getCookieVal(key) {
  return Cookies.get(key)
}

export function removeCookie(key) {
  return Cookies.remove(key)
}
