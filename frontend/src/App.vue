<template>
  <router-view />
</template>

<script setup>
</script>

<style>
/* ==================== CSS 变量设计系统 ==================== */
:root {
  /* 品牌色 */
  --color-primary:        #5b6cf9;
  --color-primary-light:  #7c8dfb;
  --color-primary-dark:   #3d4fd9;
  --color-primary-bg:     rgba(91, 108, 249, 0.08);
  --color-primary-glow:   rgba(91, 108, 249, 0.3);

  /* 辅助色 */
  --color-accent:         #06c8a8;
  --color-accent-light:   #2ddec0;
  --color-accent-bg:      rgba(6, 200, 168, 0.08);

  /* 侧边栏专用 */
  --sidebar-bg:           #0f1623;
  --sidebar-border:       rgba(255, 255, 255, 0.06);
  --sidebar-active-bg:    rgba(91, 108, 249, 0.18);
  --sidebar-active-glow:  rgba(91, 108, 249, 0.4);
  --sidebar-text:         rgba(255, 255, 255, 0.55);
  --sidebar-text-hover:   rgba(255, 255, 255, 0.9);
  --sidebar-text-active:  #ffffff;

  /* 页面背景 */
  --bg-page:              #f4f6fb;
  --bg-card:              #ffffff;
  --bg-hover:             #f0f2f9;
  --bg-subtle:            #f8f9fd;

  /* 文字 */
  --text-primary:         #1a1d2e;
  --text-secondary:       #4b5473;
  --text-muted:           #9199b8;
  --text-placeholder:     #c2c8e4;

  /* 边框 */
  --border-color:         #e6e9f4;
  --border-color-dark:    #d0d5ec;

  /* 阴影 */
  --shadow-sm:            0 1px 4px rgba(15, 22, 35, 0.06);
  --shadow-md:            0 4px 16px rgba(15, 22, 35, 0.08);
  --shadow-lg:            0 8px 32px rgba(15, 22, 35, 0.12);
  --shadow-primary:       0 6px 20px rgba(91, 108, 249, 0.3);

  /* 圆角 */
  --radius-sm:            6px;
  --radius-md:            12px;
  --radius-lg:            16px;
  --radius-xl:            24px;
  --radius-full:          9999px;

  /* 字体 */
  --font-body:            'PingFang SC', 'Hiragino Sans GB', 'Microsoft YaHei', sans-serif;
  --font-serif:           'Noto Serif SC', 'STSong', 'SimSun', serif;
  --font-mono:            'JetBrains Mono', 'Fira Code', 'Consolas', monospace;

  /* 过渡 */
  --transition-fast:      0.15s cubic-bezier(0.4, 0, 0.2, 1);
  --transition-normal:    0.25s cubic-bezier(0.4, 0, 0.2, 1);
  --transition-slow:      0.4s cubic-bezier(0.4, 0, 0.2, 1);
}

/* ==================== 全局基础样式 ==================== */
*, *::before, *::after {
  margin: 0;
  padding: 0;
  box-sizing: border-box;
}

html { font-size: 14px; }

body {
  font-family: var(--font-body);
  background-color: var(--bg-page);
  color: var(--text-primary);
  line-height: 1.6;
  -webkit-font-smoothing: antialiased;
  -moz-osx-font-smoothing: grayscale;
}

/* ==================== 滚动条 ==================== */
::-webkit-scrollbar { width: 5px; height: 5px; }
::-webkit-scrollbar-track { background: transparent; }
::-webkit-scrollbar-thumb {
  background: var(--border-color-dark);
  border-radius: 10px;
}
::-webkit-scrollbar-thumb:hover { background: var(--text-muted); }

/* ==================== Element Plus 覆盖样式 ==================== */
.el-button--primary {
  background: var(--color-primary) !important;
  border-color: var(--color-primary) !important;
  font-weight: 500;
  letter-spacing: 0.02em;
}
.el-button--primary:hover, .el-button--primary:focus {
  background: var(--color-primary-light) !important;
  border-color: var(--color-primary-light) !important;
  box-shadow: var(--shadow-primary) !important;
  transform: translateY(-1px);
}
.el-button { transition: all var(--transition-fast) !important; }

.el-input__wrapper {
  border-radius: var(--radius-sm) !important;
  box-shadow: 0 0 0 1px var(--border-color) !important;
  transition: box-shadow var(--transition-fast) !important;
}
.el-input__wrapper:hover {
  box-shadow: 0 0 0 1px var(--border-color-dark) !important;
}
.el-input__wrapper.is-focus {
  box-shadow: 0 0 0 2px var(--color-primary-glow) !important;
}

.el-textarea__inner {
  border-radius: var(--radius-sm) !important;
  transition: box-shadow var(--transition-fast) !important;
}
.el-textarea__inner:focus {
  box-shadow: 0 0 0 2px var(--color-primary-glow) !important;
}

.el-card {
  border: 1px solid var(--border-color) !important;
  border-radius: var(--radius-lg) !important;
  box-shadow: var(--shadow-sm) !important;
}

.el-dialog {
  border-radius: var(--radius-lg) !important;
  box-shadow: var(--shadow-lg) !important;
}
.el-dialog__header { padding: 20px 24px 0 !important; }
.el-dialog__body { padding: 16px 24px 20px !important; }
.el-dialog__footer { padding: 0 24px 20px !important; }

.el-drawer { border-radius: var(--radius-lg) var(--radius-lg) 0 0 !important; }
.el-drawer__header { padding: 20px 24px !important; margin-bottom: 0 !important; }
.el-drawer__body { padding: 16px 24px !important; }

/* ==================== 动画关键帧 ==================== */
@keyframes fadeInUp {
  from { opacity: 0; transform: translateY(16px); }
  to   { opacity: 1; transform: translateY(0); }
}
@keyframes fadeIn {
  from { opacity: 0; }
  to   { opacity: 1; }
}
@keyframes scaleIn {
  from { opacity: 0; transform: scale(0.96); }
  to   { opacity: 1; transform: scale(1); }
}
@keyframes shimmer {
  0%   { background-position: -200% center; }
  100% { background-position:  200% center; }
}
@keyframes pulse-dot {
  0%, 80%, 100% { transform: scale(0.7); opacity: 0.4; }
  40%           { transform: scale(1.1); opacity: 1; }
}
@keyframes cursor-blink {
  0%, 100% { opacity: 1; }
  50%       { opacity: 0; }
}
</style>
