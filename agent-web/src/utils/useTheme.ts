import { ref } from 'vue'

export interface ThemePreset {
  name: string
  key: string
  color: string
}

export const THEME_PRESETS: ThemePreset[] = [
  { name: '科技电光蓝', key: 'tech-blue', color: '#2563eb' },
  { name: '极简钛金灰', key: 'titanium-gray', color: '#475569' },
  { name: '星空罗兰紫', key: 'deep-violet', color: '#7c3aed' },
  { name: '极客翡翠绿', key: 'emerald-green', color: '#0d9488' }
]

const isDark = ref(false)
const currentThemeColor = ref('#2563eb')

export function useTheme() {
  const initTheme = () => {
    // 1. Read dark mode
    const savedDark = localStorage.getItem('agent_theme_dark')
    if (savedDark !== null) {
      isDark.value = savedDark === 'true'
    } else {
      isDark.value = window.matchMedia && window.matchMedia('(prefers-color-scheme: dark)').matches
    }
    applyDarkMode(isDark.value)

    // 2. Read primary color
    const savedColor = localStorage.getItem('agent_theme_color')
    if (savedColor) {
      currentThemeColor.value = savedColor
    }
    applyPrimaryColor(currentThemeColor.value)
  }

  const toggleDarkMode = () => {
    isDark.value = !isDark.value
    localStorage.setItem('agent_theme_dark', String(isDark.value))
    applyDarkMode(isDark.value)
  }

  const setPrimaryColor = (color: string) => {
    currentThemeColor.value = color
    localStorage.setItem('agent_theme_color', color)
    applyPrimaryColor(color)
  }

  const applyDarkMode = (dark: boolean) => {
    const root = document.documentElement
    if (dark) {
      root.classList.add('dark')
    } else {
      root.classList.remove('dark')
    }
  }

  const applyPrimaryColor = (color: string) => {
    const root = document.documentElement
    root.style.setProperty('--theme-primary', color)
    root.style.setProperty('--theme-primary-hover', adjustColorBrightness(color, -15))
    root.style.setProperty('--theme-primary-active', adjustColorBrightness(color, -25))
    root.style.setProperty('--theme-primary-light', hexToRgba(color, 0.08))
    root.style.setProperty('--theme-primary-light-hover', hexToRgba(color, 0.16))
    root.style.setProperty('--theme-primary-gradient', `linear-gradient(135deg, ${color} 0%, ${adjustColorBrightness(color, 20)} 100%)`)
    root.style.setProperty('--el-color-primary', color)
  }

  return {
    isDark,
    currentThemeColor,
    themePresets: THEME_PRESETS,
    initTheme,
    toggleDarkMode,
    setPrimaryColor
  }
}

// Utility: Hex to RGBA
function hexToRgba(hex: string, alpha: number): string {
  let c = hex.replace('#', '')
  if (c.length === 3) {
    c = c.split('').map(x => x + x).join('')
  }
  const num = parseInt(c, 16)
  const r = (num >> 16) & 255
  const g = (num >> 8) & 255
  const b = num & 255
  return `rgba(${r}, ${g}, ${b}, ${alpha})`
}

// Utility: Adjust Hex Color Brightness
function adjustColorBrightness(hex: string, percent: number): string {
  let c = hex.replace('#', '')
  if (c.length === 3) {
    c = c.split('').map(x => x + x).join('')
  }
  const num = parseInt(c, 16)
  let r = (num >> 16) + Math.round(255 * (percent / 100))
  let g = ((num >> 8) & 0x00ff) + Math.round(255 * (percent / 100))
  let b = (num & 0x0000ff) + Math.round(255 * (percent / 100))

  r = Math.min(255, Math.max(0, r))
  g = Math.min(255, Math.max(0, g))
  b = Math.min(255, Math.max(0, b))

  return `#${((1 << 24) + (r << 16) + (g << 8) + b).toString(16).slice(1)}`
}
