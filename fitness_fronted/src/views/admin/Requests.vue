<template>
  <div>
    <div class="page-title">求助业务管理</div>
    <div class="page-card">
      <div class="toolbar">
      </div>
      <el-table :data="helpRequests" border stripe style="width:100%">
      <el-table-column prop="id" label="申请ID" width="90" />
      <el-table-column prop="therapistName" label="康复师" width="110" />
      <el-table-column prop="statusText" label="状态" width="100" />
      <el-table-column prop="createdAt" label="提交时间" width="160" />
      </el-table>
      <div class="demo-tip">本页仅展示业务元数据，用于管理与异常排查，不开放授权资料正文。当前为演示数据。</div>
    </div>
  </div>
</template>
<script setup>
import { helpRequests } from '../../api/mockData'
</script>
