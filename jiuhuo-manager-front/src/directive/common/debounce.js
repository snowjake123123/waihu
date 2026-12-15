

function debounce(fn, delay) {
  let timeoutId = null
  return (...args) => {
    if (timeoutId !== null) {
      clearTimeout(timeoutId)
    }
    timeoutId = window.setTimeout(() => {
      fn(...args)
    }, delay)
  }
}

function vDebounce(el, binding) {
  if (typeof binding.value !== 'function') {
    throw new Error('Directive value must be a function')
  }

  const delay = binding.arg ? parseInt(binding.arg, 10) : 300 // 默认延迟300ms
  el['onVDebounceClick'] = debounce(binding.value, delay)

  el.addEventListener('click', el['onVDebounceClick'])
}

function unbind(el) {
  el.removeEventListener('click', el['onVDebounceClick'])
}

export const vDebounceDirective = {
  beforeMount(el, binding) {
    vDebounce(el, binding)
  },
  unmounted(el) {
    unbind(el)
  }
}
