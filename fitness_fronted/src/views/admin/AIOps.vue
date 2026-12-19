<template>
  <div>
    <div class="page-title">AI 服务管理（占位）</div>
    <div class="page-card">
      <div class="toolbar">
      <el-tag type="info">AI 模块待开发</el-tag>
      </div>
      <el-table :data="knowledgeDocs" border stripe style="width:100%">
      <el-table-column prop="title" label="文档" width="260" />
      <el-table-column prop="status" label="处理状态" width="120" />
      <el-table-column prop="updatedAt" label="更新时间" width="140" />
      </el-table>
      <div class="demo-tip">AI 模块将在后续阶段实现；届时本页展示服务状态、索引状态与调用日志。当前为演示数据。</div>
    </div>
  </div>
</template>
<script setup>
import { knowledgeDocs } from '../../api/mockData'
</script>
