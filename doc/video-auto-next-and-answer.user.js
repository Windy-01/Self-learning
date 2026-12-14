// ==UserScript==
// @name         智慧树：视频自动下一节与已知答案作答
// @namespace    selflearning.zhihuishu.video-helper
// @version      1.0.2
// @description  适配 studyvideoh5.zhihuishu.com：视频结束后进入下一未完成视频；仅按弹窗内已显示的正确答案选择单选/多选。检测到验证码或异常行为提示会立即停止。
// @match        https://studyvideoh5.zhihuishu.com/*
// @run-at       document-idle
// @grant        none
// ==/UserScript==

/*
 * 已验证的页面节点（2026-11-18）：
 * - 视频：#vjs_container_html5_api（Video.js 原生 video）
 * - 视频目录项：li.clearfix.video，当前项额外带 .current_play
 * - 已完成标识：b.time_icofinish
 * - 选择题容器：.topic（可能位于 Element UI 对话框中）
 *
 * 不会修改播放速度、跳过时长或伪造学习进度。
 * 仅在题目 DOM 已呈现“正确答案：A/B/C/D”时选择；答案未知时不猜测、不提交。
 * 检测到验证码、异常行为或陌生的阻断弹窗时停止，需人工处理后刷新页面。
 */

(() => {
  'use strict';

  const SETTINGS = {
    nextDelayMs: 1800, // 先让站点写入本节完成进度，再选择目录中的下一节。
    scanEveryMs: 1000,
    answerSubmitDelayMs: 400,
  };

  const VERSION = '1.0.2';
  const state = { stopped: false, stopReason: '', video: null, selectingNext: false, answering: false };
  const normalise = (value) => (value || '').replace(/\s+/g, ' ').trim();
  const log = (...values) => console.info('[智慧树助手]', ...values);
  const visible = (element) => {
    if (!element || !element.isConnected) return false;
    const style = getComputedStyle(element);
    const rect = element.getBoundingClientRect();
    return style.display !== 'none' && style.visibility !== 'hidden' && style.opacity !== '0' &&
      rect.width > 8 && rect.height > 8;
  };

  // 智慧树会预加载验证码 iframe；仅凭宽高无法区分它与真正弹出的验证码。
  // 这里额外要求元素与浏览器视口相交，并且其中心点没有被其它页面元素遮住。
  const visibleOnScreen = (element) => {
    if (!visible(element)) return false;
    const rect = element.getBoundingClientRect();
    if (rect.right <= 0 || rect.bottom <= 0 || rect.left >= innerWidth || rect.top >= innerHeight) return false;
    const x = Math.max(0, Math.min(innerWidth - 1, rect.left + rect.width / 2));
    const y = Math.max(0, Math.min(innerHeight - 1, rect.top + rect.height / 2));
    const topElement = document.elementFromPoint(x, y);
    return !!topElement && (topElement === element || element.contains(topElement));
  };

  function stop(reason) {
    if (state.stopped) return;
    state.stopped = true;
    state.stopReason = reason;
    console.warn('[智慧树助手] 已停止：' + reason);
    window.alert('智慧树助手已停止：' + reason + '\n请人工处理后刷新页面，再重新运行脚本。');
  }

  function verificationOrBlocker() {
    // 当前页会预创建腾讯 turing captcha iframe；只在真正出现在前台时停止。
    const captcha = [...document.querySelectorAll(
      'iframe[src*="captcha"], iframe[src*="turing"], .geetest_holder, .nc-container, .h-captcha, .g-recaptcha',
    )].find(visibleOnScreen);
    if (captcha) return '检测到验证码/人机验证';

    const blocking = [...document.querySelectorAll('[role="dialog"], .dialog, .el-dialog')]
      .filter(visibleOnScreen)
      .map((element) => normalise(element.innerText))
      .some((text) => /异常行为|课程锁定|安全验证|人机验证|拖动滑块|验证码/.test(text));
    return blocking ? '检测到异常学习或安全验证提示' : '';
  }

  function videoItems() {
    return [...document.querySelectorAll('li.clearfix.video')].filter(visible);
  }

  function isCompleted(item) {
    const progress = item.querySelector('[role="progressbar"]');
    return !!item.querySelector('b.time_icofinish') || Number(progress?.getAttribute('aria-valuenow')) >= 100;
  }

  function selectNextVideo() {
    if (state.stopped || state.selectingNext) return;
    const reason = verificationOrBlocker();
    if (reason) return stop(reason);

    const items = videoItems();
    const currentIndex = items.findIndex((item) => item.classList.contains('current_play'));
    if (currentIndex < 0) return log('未定位到当前目录项，未自动切换。');

    // 仅选择当前项之后的下一条未完成视频，不回头重播、也不跳章节。
    const next = items.slice(currentIndex + 1).find((item) => !isCompleted(item));
    if (!next) return log('当前章节之后没有未完成视频。');

    state.selectingNext = true;
    log('视频结束，切换至：', normalise(next.innerText));
    next.click();
    window.setTimeout(() => { state.selectingNext = false; }, SETTINGS.nextDelayMs);
  }

  function attachVideo(video) {
    if (video === state.video) return;
    state.video = video;
    video.addEventListener('ended', () => {
      if (!state.stopped) window.setTimeout(selectNextVideo, SETTINGS.nextDelayMs);
    });
    log('已监听视频：', video.id || '(未命名 video)');
  }

  function answerLetters(topic) {
    const match = normalise(topic.innerText)
      .match(/正确答案\s*[：:]\s*([A-D](?:\s*[,，、/和及]\s*[A-D])*)/i);
    return match ? [...new Set(match[1].match(/[A-D]/gi).map((letter) => letter.toUpperCase()))] : [];
  }

  function optionElements(topic) {
    const candidates = [...topic.querySelectorAll(
      'label, .el-radio, .el-checkbox, .option, .answer-item, [role="radio"], [role="checkbox"]',
    )].filter(visible);
    // label 与内部控件会同时命中；只保留外层选项，避免重复点击。
    return candidates.filter((candidate) => !candidates.some((other) => other !== candidate && other.contains(candidate)));
  }

  function optionLetter(option, index) {
    const text = normalise(option.getAttribute('data-option') || option.getAttribute('data-value') || option.innerText);
    return (text.match(/^([A-D])(?:[.．、:：\s]|$)/i)?.[1] || String.fromCharCode(65 + index)).toUpperCase();
  }

  function clickOption(option) {
    const input = option.matches('input') ? option : option.querySelector('input');
    (option.closest('label') || input || option).click();
  }

  function submitButtonNear(topic) {
    const panel = topic.closest('[role="dialog"], .el-dialog, .el-message-box, .popup') || topic.parentElement;
    return panel && [...panel.querySelectorAll('button, [role="button"], .primary-btn')].find((button) => {
      const text = normalise(button.innerText || button.getAttribute('aria-label'));
      return visible(button) && !button.disabled && /^(提交|确定|确认|下一题)$/.test(text);
    });
  }

  function answerTopics() {
    if (state.stopped || state.answering) return;
    const reason = verificationOrBlocker();
    if (reason) return stop(reason);

    const topics = [...document.querySelectorAll('.topic')].filter(visible);
    if (!topics.length) return;
    state.answering = true;
    try {
      let allKnown = true;
      for (const topic of topics) {
        const answers = answerLetters(topic);
        const options = optionElements(topic);
        if (!answers.length || !options.length) {
          allKnown = false;
          log('题目没有可用的已显示答案，等待人工处理：', normalise(topic.innerText).slice(0, 80));
          continue;
        }
        options.forEach((option, index) => {
          if (answers.includes(optionLetter(option, index))) clickOption(option);
        });
        log('已选择题目答案：', answers.join('、'));
      }
      // 只在全部可见题目均有站点已显示答案时提交，绝不提交部分作答结果。
      if (allKnown) {
        const button = submitButtonNear(topics[0]);
        if (button) window.setTimeout(() => button.click(), SETTINGS.answerSubmitDelayMs);
      }
    } finally {
      state.answering = false;
    }
  }

  function tick() {
    if (state.stopped) return;
    const reason = verificationOrBlocker();
    if (reason) return stop(reason);
    const video = document.querySelector('#vjs_container_html5_api, #vjs_container video');
    if (video && visible(video)) attachVideo(video);
    answerTopics();
  }

  new MutationObserver(tick).observe(document.documentElement, { childList: true, subtree: true });
  window.setInterval(tick, SETTINGS.scanEveryMs);
  // 仅供排错查看，不修改课程数据。控制台输入 window.__zhihuishuVideoHelper 可查看状态。
  window.__zhihuishuVideoHelper = {
    version: VERSION,
    get stopped() { return state.stopped; },
    get stopReason() { return state.stopReason; },
  };
  log('已启动 v' + VERSION);
  tick();
})();
