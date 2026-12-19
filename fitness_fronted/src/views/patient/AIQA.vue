<template>
  <div class="ai-page">
    <div class="page-header">
      <div>
        <div class="page-title">AI 康复咨询助手</div>
        <p class="page-sub">基于康复知识库检索的智能问答，为您的康复问题提供参考</p>
      </div>
      <span class="kb-badge">● 知识库已连接 · 演示模式</span>
    </div>

    <div class="ai-layout">
      <!-- 左：会话列表 -->
      <aside class="sessions">
        <el-button type="primary" style="width:100%" @click="newSession">+ 新建对话</el-button>
        <div class="session-label">历史对话</div>
        <div class="session-item" v-for="s in sessions" :key="s.id" :class="{active: currentId===s.id}" @click="selectSession(s)">
          <div class="session-title">{{ s.title }}</div>
          <div class="session-preview">{{ s.last }}</div>
          <div class="session-time">{{ s.time }}</div>
        </div>
        <div class="session-tip">当前为界面预览，AI 模块将在后续接入</div>
      </aside>

      <!-- 中：对话区 -->
      <section class="chat-panel">
        <div class="chat-head">
          <span>对话内容</span>
          <span class="chat-head-note">参考来源将随回答一并展示</span>
        </div>
        <div class="chat-body">
          <div class="message user">
            <div class="msg-avatar">我</div>
            <div class="msg-wrap">
              <div class="bubble">{{ question0 }}</div>
              <div class="msg-time">10:24</div>
            </div>
          </div>

          <div class="message ai">
            <div class="msg-avatar ai-avatar">AI</div>
            <div class="msg-wrap">
              <div class="bubble answer">
                <div class="risk-warning">
                  <strong>高风险提示</strong>
                  <p>如疼痛持续加重、出现明显肿胀或关节不稳，请及时联系专业康复师，避免自行判断延误处理。</p>
                </div>
                <p class="answer-text">您好！根据您的描述（长跑后右膝外侧及髌骨下方疼痛、上下坡受限、弯曲受限），结合康复知识库内容分析如下：</p>
                <p class="answer-sub">可能原因分析</p>
                <ul>
                  <li>髌腱炎：长跑后髌腱区域的典型劳损反应</li>
                  <li>髌股关节不适：上下坡及弯曲时症状明显</li>
                  <li>运动负荷增加：近期跑量或强度上升的影响</li>
                </ul>
                <p class="answer-sub">初步处理建议</p>
                <ul>
                  <li>休息：暂停跑跳等高冲击活动，观察症状变化</li>
                  <li>冰敷：局部冰敷 15–20 分钟，每日 3–4 次</li>
                  <li>逐步恢复：症状缓解后从低负荷训练开始</li>
                </ul>
                <div class="source-box">
                  <span class="source-title">知识来源</span>
                  <span class="source-tag">《常见膝关节韧带损伤早期康复训练指南》</span>
                  <span class="source-tag">《运动康复中的常见误区》</span>
                </div>
                <div class="recommend">
                  <span class="rec-avatar">李</span>
                  <div class="rec-info">
                    <strong>推荐康复师 · 李康复</strong>
                    <div>运动损伤康复 · 擅长膝关节损伤评估与训练指导</div>
                  </div>
                  <el-button size="small" type="primary" @click="$router.push('/patient/therapists')">发起咨询</el-button>
                </div>
              </div>
              <div class="msg-time">AI 助手 · 演示内容</div>
            </div>
          </div>

          <div class="message user" v-for="m in extraMessages" :key="m.id">
            <div class="msg-avatar">我</div>
            <div class="msg-wrap"><div class="bubble">{{ m.content }}</div><div class="msg-time">现在</div></div>
          </div>
          <div class="message ai" v-for="m in aiReplies" :key="m.id">
            <div class="msg-avatar ai-avatar">AI</div>
            <div class="msg-wrap"><div class="bubble answer"><p class="answer-text">{{ m.content }}</p></div><div class="msg-time">AI 助手 · 演示回复</div></div>
          </div>
        </div>

        <div class="chat-input">
          <el-input v-model="input" placeholder="输入您的问题或症状，例如：跑步后膝盖不适如何恢复？" @keyup.enter="send" />
          <el-button type="primary" @click="send">发送</el-button>
        </div>
      </section>

      <!-- 右：症状提取 -->
      <aside class="symptom">
        <div class="side-title">症状信息提取</div>
        <p class="side-desc">AI 从对话中提取的结构化特征</p>
        <div class="feature-list">
          <div class="feature"><span>部位</span><strong>{{ symptom.parts }}</strong></div>
          <div class="feature"><span>疼痛等级</span><strong>{{ symptom.painLevel }}</strong></div>
          <div class="feature"><span>持续时间</span><strong>{{ symptom.duration }}</strong></div>
          <div class="feature"><span>诱发因素</span><strong>{{ symptom.trigger }}</strong></div>
          <div class="feature"><span>高敏部位</span><strong>{{ symptom.tenderArea }}</strong></div>
          <div class="feature"><span>伴随症状</span><strong>{{ symptom.accompany }}</strong></div>
        </div>
        <div class="diagnosis">
          <div class="sub-title">可能方向（仅供参考）</div>
          <p>{{ symptom.possibleDiagnosis }}</p>
        </div>
        <div class="tests">
          <div class="sub-title">建议评估与检查</div>
          <ul><li v-for="t in symptom.tests" :key="t">{{ t }}</li></ul>
        </div>
        <el-button class="summary-btn" @click="genSummary">生成阶段摘要</el-button>
        <p class="side-foot">信息将同步至阶段康复档案</p>
      </aside>
    </div>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { useRoute } from 'vue-router'
import { ElMessage } from 'element-plus'
import { aiSessions, symptomTags } from '../../api/mockData'

const route = useRoute()
const sessions = ref([...aiSessions])
const currentId = ref(aiSessions[0].id)
const symptom = symptomTags
const question0 = ref('医生您好，我昨天跑完10公里后，右膝外侧和髌骨下方疼痛明显，上下楼梯尤其明显，现在弯曲也有些受限。以前没有出现过这种情况，请问这是怎么回事？该怎么处理？')
const input = ref('')
const extraMessages = ref([])
const aiReplies = ref([])

function newSession() {
  const id = Date.now()
  sessions.value.unshift({ id, title: '新对话', time: '今天', last: '开始新的咨询' })
  currentId.value = id
  extraMessages.value = []
  aiReplies.value = []
  ElMessage.success('已新建对话（演示）')
}
function selectSession(s) {
  currentId.value = s.id
  extraMessages.value = []
  aiReplies.value = []
}
function send() {
  if (!input.value.trim()) return
  extraMessages.value.push({ id: Date.now(), content: input.value })
  input.value = ''
  setTimeout(() => {
    aiReplies.value.push({ id: Date.now(), content: '【演示回复】AI 模块接入后，这里将展示基于知识库检索生成的回答，并标注参考来源与风险提示。' })
  }, 400)
}
function genSummary() { ElMessage.success('阶段摘要已生成（演示），可在「阶段康复总结」查看') }

onMounted(() => {
  if (route.query.q) input.value = route.query.q
})
</script>

<style>
.page-header { display: flex; align-items: flex-start; justify-content: space-between; margin-bottom: 16px; }
.page-sub { font-size: 13px; color: var(--text-2); margin-top: 4px; }
.kb-badge { font-size: 12px; color: var(--g); border: 1px solid var(--g); padding: 5px 10px; background: var(--g-light); }
.ai-layout { display: grid; grid-template-columns: 220px 1fr 290px; gap: 14px; align-items: start; }
.sessions, .symptom { background: #fff; border: 1px solid var(--line); padding: 14px; }
.session-label { font-size: 12px; color: var(--text-3); margin: 16px 0 8px; padding-top: 14px; border-top: 1px solid var(--line); }
.session-item { padding: 10px; cursor: pointer; border: 1px solid transparent; margin-bottom: 6px; }
.session-item:hover { background: #f7f9f8; }
.session-item.active { background: var(--g-light); border-color: var(--g); }
.session-title { font-size: 13px; font-weight: 600; }
.session-preview { font-size: 11px; color: var(--text-2); margin-top: 4px; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.session-time { font-size: 10px; color: var(--text-3); margin-top: 4px; }
.session-tip { font-size: 11px; color: var(--text-3); line-height: 1.6; padding-top: 12px; border-top: 1px solid var(--line); margin-top: 12px; }
.chat-panel { background: #fff; border: 1px solid var(--line); display: flex; flex-direction: column; height: 680px; }
.chat-head { display: flex; align-items: center; justify-content: space-between; padding: 13px 16px; border-bottom: 1px solid var(--line); font-size: 14px; font-weight: 600; }
.chat-head-note { font-size: 11px; color: var(--text-3); font-weight: 400; }
.chat-body { flex: 1; overflow-y: auto; padding: 18px; }
.message { display: flex; gap: 10px; margin-bottom: 18px; }
.message.user { flex-direction: row-reverse; }
.msg-avatar { width: 32px; height: 32px; flex-shrink: 0; background: #e8edf0; color: var(--text-2); display: flex; align-items: center; justify-content: center; font-size: 12px; font-weight: 600; }
.ai-avatar { background: var(--g); color: #fff; }
.msg-wrap { max-width: 82%; }
.bubble { background: #f5f7f6; padding: 12px 14px; font-size: 13px; line-height: 1.8; color: var(--text); }
.message.user .bubble { background: var(--g-light); }
.bubble.answer { background: #fff; border: 1px solid var(--line); }
.msg-time { font-size: 10px; color: var(--text-3); margin-top: 5px; }
.message.user .msg-time { text-align: right; }
.risk-warning { background: #fdf2f2; border: 1px solid #e8b4b4; border-left: 3px solid #c0504d; padding: 10px 12px; margin-bottom: 12px; }
.risk-warning strong { color: #b23a3a; font-size: 13px; }
.risk-warning p { font-size: 12px; line-height: 1.7; color: #8a4a4a; margin-top: 4px; }
.answer-text { font-size: 13px; line-height: 1.8; }
.answer-sub { font-size: 13px; font-weight: 600; margin: 12px 0 4px; }
.bubble ul { margin: 4px 0 4px 18px; }
.bubble li { font-size: 12px; line-height: 1.8; color: var(--text-2); }
.source-box { margin-top: 14px; padding-top: 12px; border-top: 1px solid var(--line); }
.source-title { display: block; font-size: 11px; color: var(--text-3); margin-bottom: 6px; }
.source-tag { display: inline-block; font-size: 11px; color: var(--g); background: var(--g-light); border: 1px solid #cfe6d7; padding: 3px 8px; margin: 0 6px 6px 0; }
.recommend { display: flex; align-items: center; gap: 10px; margin-top: 12px; padding: 10px; border: 1px solid var(--line); background: #f7faf8; }
.rec-avatar { width: 34px; height: 34px; background: var(--g); color: #fff; display: flex; align-items: center; justify-content: center; font-weight: 600; flex-shrink: 0; }
.rec-info { flex: 1; min-width: 0; }
.rec-info strong { font-size: 12px; }
.rec-info div { font-size: 11px; color: var(--text-2); margin-top: 2px; }
.chat-input { display: flex; gap: 10px; padding: 14px 16px; border-top: 1px solid var(--line); }
.chat-input .el-input { flex: 1; }
.side-title { font-size: 15px; font-weight: 600; padding-left: 9px; border-left: 3px solid var(--g); }
.side-desc { font-size: 11px; color: var(--text-3); margin: 8px 0 14px; }
.feature { display: flex; justify-content: space-between; padding: 8px 0; border-bottom: 1px solid var(--line); font-size: 12px; }
.feature span { color: var(--text-2); }
.feature strong { color: var(--text); }
.diagnosis, .tests { margin-top: 16px; }
.sub-title { font-size: 12px; color: var(--text-2); margin-bottom: 6px; }
.diagnosis p { font-size: 13px; font-weight: 600; color: var(--g-dark); }
.tests ul { margin-left: 16px; }
.tests li { font-size: 12px; color: var(--text-2); line-height: 1.8; }
.summary-btn { width: 100%; margin-top: 18px; }
.side-foot { font-size: 10px; color: var(--text-3); text-align: center; margin-top: 8px; }
@media (max-width: 1200px) { .ai-layout { grid-template-columns: 190px 1fr; } .symptom { grid-column: 1 / -1; } }
</style>
