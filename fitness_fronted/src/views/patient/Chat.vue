<template>
  <div>
    <div class="page-title">在线沟通</div>
    <el-alert type="info" :closable="false" style="margin-bottom:16px"
      title="当前会话状态：服务中。服务完成后历史消息可查看，但不能继续发送。" />
    <el-row :gutter="16">
      <el-col :span="7">
        <div class="page-card">
          <div class="page-title" style="font-size:15px">会话列表</div>
          <div class="session-item active">
            <div class="session-name">李康复 <el-tag size="small" type="success">服务中</el-tag></div>
            <div class="session-preview">建议近期减少跑量，做股四头肌训练…</div>
          </div>
        </div>
      </el-col>
      <el-col :span="17">
        <div class="page-card chat-card">
          <div class="chat-header">与 李康复 的沟通</div>
          <div class="msg" v-for="m in messages" :key="m.id" :class="m.sender">
            <div class="avatar">{{ m.senderName.slice(0,1) }}</div>
            <div class="bubble">
              <div class="sender">{{ m.senderName }} · {{ m.createdAt }}</div>
              <div class="content">{{ m.content }}</div>
            </div>
          </div>
          <div class="input-area">
            <el-input v-model="input" placeholder="输入消息…" @keyup.enter="send" />
            <el-button type="primary" @click="send">发送</el-button>
          </div>
        </div>
      </el-col>
    </el-row>
  </div>
</template>
<script setup>
import { ref } from 'vue'
import { ElMessage } from 'element-plus'
import { chatMessages } from '../../api/mockData'
const messages = ref([...chatMessages])
const input = ref('')
function send() {
  if (!input.value.trim()) return
  messages.value.push({ id: Date.now(), sender: 'patient', senderName: '张小明', content: input.value, createdAt: '现在' })
  input.value = ''
  ElMessage.success('消息已发送（演示）')
}
</script>
<style scoped>
.session-item { padding:12px; border-radius:6px; cursor:pointer; }
.session-item.active { background:var(--g-light); }
.session-name { font-size:14px; font-weight:600; color:#1e293b; display:flex; align-items:center; gap:8px; }
.session-preview { font-size:12px; color:#94a3b8; margin-top:6px; }
.chat-card { height:600px; display:flex; flex-direction:column; }
.chat-header { font-size:15px; font-weight:600; padding-bottom:12px; border-bottom:1px solid #e2e8f0; }
.msg { display:flex; gap:10px; margin-top:16px; }
.msg.patient { flex-direction:row-reverse; }
.avatar { width:34px; height:34px; border-radius:2px; background:var(--g); color:#fff; display:flex; align-items:center; justify-content:center; font-size:13px; flex-shrink:0; }
.msg.patient .avatar { background:var(--g-dark); }
.bubble { max-width:70%; }
.sender { font-size:11px; color:#94a3b8; margin-bottom:4px; }
.msg.patient .sender { text-align:right; }
.content { background:#f7f9f8; padding:10px 13px; border-radius:2px; font-size:14px; line-height:1.6; color:#1e293b; }
.msg.patient .content { background:#e4f3ea; }
.input-area { margin-top:auto; display:flex; gap:10px; }
</style>
