<template>
  <div>
    <div class="page-title">康复师账号管理</div>
    <div class="page-card">
      <div class="toolbar">
      <el-button type="primary" @click="$message.success('创建康复师账号（演示）')">创建康复师账号</el-button>
      </div>
      <el-table :data="adminUsers" border stripe style="width:100%">
      <el-table-column prop="id" label="ID" width="80" />
      <el-table-column prop="username" label="登录账号" width="140" />
      <el-table-column prop="realName" label="姓名" width="120" />
      <el-table-column prop="role" label="状态" width="120" />
      </el-table>
      <div class="demo-tip">管理员可直接创建康复师账号，默认激活，首次登录需修改初始密码。当前为演示数据。</div>
    </div>
  </div>
</template>
<script setup>
import { adminUsers } from '../../api/mockData'
</script>
