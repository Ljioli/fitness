<template>
  <div>
    <div class="page-title">康复师注册审核</div>
    <div class="page-card">
      <div class="toolbar">
      <el-select placeholder="待审核" style="width:150px"><el-option label="待审核" value="pending"/></el-select>
      </div>
      <el-table :data="auditApplications" border stripe style="width:100%">
      <el-table-column prop="name" label="姓名" width="120" />
      <el-table-column prop="specialty" label="专业方向" width="150" />
      <el-table-column prop="title" label="职称" width="120" />
      <el-table-column prop="submitAt" label="提交时间" width="170" />
      <el-table-column prop="status" label="状态" width="100" />
      </el-table>
      <div class="demo-tip">审核通过后康复师才能登录；驳回后可修改资料重新提交。当前为演示数据。</div>
    </div>
  </div>
</template>
<script setup>
import { auditApplications } from '../../api/mockData'
</script>
