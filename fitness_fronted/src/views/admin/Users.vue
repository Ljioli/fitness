<template>
  <div>
    <div class="page-title">用户管理</div>
    <div class="page-card">
      <div class="toolbar">
      <el-input placeholder="搜索账号或姓名" style="width:240px" />
      </div>
      <el-table :data="adminUsers" border stripe style="width:100%">
      <el-table-column prop="id" label="ID" width="80" />
      <el-table-column prop="username" label="登录账号" width="140" />
      <el-table-column prop="realName" label="姓名" width="120" />
      <el-table-column prop="role" label="角色" width="120" />
      <el-table-column prop="enabled" label="启用" width="90" />
      </el-table>
      <div class="demo-tip">管理员仅管理账号，不查看患者健康隐私资料或聊天正文。当前为演示数据。</div>
    </div>
  </div>
</template>
<script setup>
import { adminUsers } from '../../api/mockData'
</script>
