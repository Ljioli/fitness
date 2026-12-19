<template>
  <div>
    <div class="page-title">康复知识管理</div>
    <div class="page-card">
      <div class="toolbar">
        <el-input placeholder="搜索文档标题" style="width:240px" />
        <el-select placeholder="全部分类" style="width:160px"><el-option label="膝关节康复" value="1"/></el-select>
        <el-button type="primary" @click="$message.success('上传文档（演示）：将调用 Python AI 模块切分并向量化')">上传文档</el-button>
      </div>
      <el-table :data="knowledgeDocs" border stripe style="width:100%">
        <el-table-column prop="id" label="ID" width="70" />
        <el-table-column prop="title" label="文档标题" width="280" />
        <el-table-column prop="category" label="分类" width="140" />
        <el-table-column prop="status" label="处理状态" width="120">
          <template #default="{row}"><el-tag :type="row.status==='success'?'success':(row.status==='pending'?'warning':'danger')" size="small">{{ row.status }}</el-tag></template>
        </el-table-column>
        <el-table-column prop="enabled" label="启用" width="90" />
        <el-table-column prop="updatedAt" label="更新时间" width="130" />
        <el-table-column label="操作" width="130">
          <template #default><el-button type="primary" link size="small">编辑</el-button><el-button type="danger" link size="small">删除</el-button></template>
        </el-table-column>
      </el-table>
      <div class="demo-tip">文档上传后需经 Python AI 模块处理：清洗 → 切分 → 向量化 → 写入 Chroma；页面可查看处理状态。当前为演示数据。</div>
    </div>
  </div>
</template>
<script setup>
import { knowledgeDocs } from '../../api/mockData'
</script>
