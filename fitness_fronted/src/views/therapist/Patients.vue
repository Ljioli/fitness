<template>
  <div>
    <div class="page-title">服务中患者</div>
    <div class="page-card">
      <div class="toolbar">
      <el-button type="primary" @click="$router.push('/therapist/chat')">进入沟通</el-button>
      </div>
      <el-table :data="helpRequests" border stripe style="width:100%">
      <el-table-column prop="id" label="申请ID" width="90" />
      <el-table-column prop="therapistName" label="患者" width="110" />
      <el-table-column prop="authScope" label="本次授权范围" width="240" />
      <el-table-column prop="statusText" label="服务状态" width="100" />
      <el-table-column prop="createdAt" label="提交时间" width="160" />
      </el-table>
      <div class="demo-tip">访问权限绑定具体申请，不因曾建立服务关系而继承其他申请的授权。当前为演示数据。</div>
    </div>
  </div>
</template>
<script setup>
import { helpRequests } from '../../api/mockData'
</script>
