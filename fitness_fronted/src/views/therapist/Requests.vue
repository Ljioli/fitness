<template>
  <div>
    <div class="page-title">求助申请处理</div>
    <div class="page-card">
      <div class="toolbar">
      <el-select placeholder="全部状态" style="width:160px"><el-option label="待处理" value="pending"/><el-option label="服务中" value="serving"/></el-select>
      </div>
      <el-table :data="helpRequests" border stripe style="width:100%">
      <el-table-column prop="id" label="申请ID" width="90" />
      <el-table-column prop="therapistName" label="患者" width="110" />
      <el-table-column prop="description" label="求助描述" width="280" />
      <el-table-column prop="statusText" label="状态" width="100" />
      <el-table-column prop="authScope" label="授权范围" width="220" />
      <el-table-column prop="createdAt" label="提交时间" width="160" />
      </el-table>
      <div class="demo-tip">受理后才能开启聊天；拒绝原因选填；仅能查看本次申请授权范围内的资料。当前为演示数据。</div>
    </div>
  </div>
</template>
<script setup>
import { helpRequests } from '../../api/mockData'
</script>
