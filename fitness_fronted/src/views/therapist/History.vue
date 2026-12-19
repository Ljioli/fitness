<template>
  <div>
    <div class="page-title">历史服务记录</div>
    <div class="page-card">
      <div class="toolbar">
      </div>
      <el-table :data="helpRequests" border stripe style="width:100%">
      <el-table-column prop="id" label="申请ID" width="90" />
      <el-table-column prop="therapistName" label="患者" width="110" />
      <el-table-column prop="statusText" label="状态" width="110" />
      <el-table-column prop="createdAt" label="提交时间" width="160" />
      </el-table>
      <div class="demo-tip">服务完成后历史记录保留，聊天转为只读。当前为演示数据。</div>
    </div>
  </div>
</template>
<script setup>
import { helpRequests } from '../../api/mockData'
</script>
