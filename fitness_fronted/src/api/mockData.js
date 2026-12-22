/**
 * 本地演示数据（仅用于在没有后端时展示页面效果）
 * 所有数据结构与后端真实接口返回保持一致，后续切换 USE_MOCK=false 即可无缝对接
 */
// [冗余清理 2026-12-22] 本文件仅 AIQA.vue 仍引用 aiSessions 与 symptomTags（RAG 接入前的占位数据）；
// 其余演示导出经 src 全量扫描无引用，已逐行注释保留以便回滚，确认无用后可整段删除。

// export const demoUsers = {
//   admin: {
//     userId: 1,
//     username: "admin",
//     realName: "系统管理员",
//     role: "admin",
//     needChangePassword: false,
//   },
//   patient: {
//     userId: 2,
//     username: "patient01",
//     realName: "张小明",
//     role: "patient",
//     needChangePassword: false,
//   },
//   therapist: {
//     userId: 3,
//     username: "therapist01",
//     realName: "李康复",
//     role: "therapist",
//     needChangePassword: false,
//   },
// };

// // 登录：根据用户名前缀判断角色；密码任意（演示）
// export function mockLogin(username, password) {
//   let role = "patient";
//   if (username === "admin") role = "admin";
//   else if (username.startsWith("therapist")) role = "therapist";
//   else if (username.startsWith("patient")) role = "patient";
//   else role = "patient";
//   const user = { ...demoUsers[role], username };
//   return { token: "demo-token-" + role, ...user };
// }

// /* ============================================================
//    患者端 C 端展示数据
//    ============================================================ */

// // 康复师信息（卡片展示 + 详情页：照片、资历、统计、擅长领域、案例、评价）
// export const therapists = [
//   {
//     id: 1,
//     name: "李康复",
//     avatarText: "李",
//     title: "高级运动康复师",
//     years: "12 年资历",
//     rating: 4.9,
//     ratingCount: 210,
//     consultCount: "1,420+",
//     specialty: "运动损伤康复",
//     tags: ["前交叉韧带术后重建", "膝关节损伤", "运动功能重建"],
//     intro:
//       "专注膝关节、踝关节运动损伤的康复评估与训练指导，擅长术后功能重建与运动能力恢复。",
//     ratingStatus: "审核通过",
//     photo: "/images/knowledge/doctor-1.jpg",
//     expertTag: "资深专家",
//     org: "华西运动医学与关节康复中心 副主任 | 资深运动损伤恢复专家",
//     stats: [
//       { label: "服务患者", value: "2,480+" },
//       { label: "满意度", value: "99.6%" },
//       { label: "治愈重返运动率", value: "92.8%" },
//     ],
//     expertise: [
//       "运动损伤康复",
//       "前交叉韧带(ACL)重建术后",
//       "关节镜术后",
//       "肩袖损伤术后功能重建",
//       "脊柱侧弯矫正",
//       "跑步步态生物力学分析",
//     ],
//     bio: "深耕运动医学与术后功能重建 12 年，曾任省队随队康复师，擅长各类运动创伤术后全周期康复方案制定与重返赛场评估。",
//     cases: [
//       {
//         title: "前交叉韧带(ACL)重建术后 12 周功能恢复案例",
//         tags: ["术后4周·步态恢复", "术后8周·抗阻训练", "术后12周·重返慢跑"],
//         desc: "患者为篮球爱好者，ACL 重建术后按分期方案训练，12 周时患侧膝关节屈伸活动度恢复至 0°-135°，单腿蹲稳定，顺利重返慢跑。",
//       },
//       {
//         title: "马拉松跑者慢性踝关节疼痛综合康复案",
//         tags: ["跑姿评估", "足底压力矫正", "功能重建"],
//         desc: "通过跑姿与足底压力评估，调整训练负荷与落地模式，配合踝周肌力与本体感觉训练，8 周后疼痛评分由 6 分降至 1 分。",
//       },
//     ],
//     reviews: [
//       {
//         name: "李*超",
//         tag: "前交叉韧带术后",
//         content:
//           "康复方案很细致，每个阶段都有明确目标和动作要点，康复师会耐心纠正动作细节，恢复进度比预期快。",
//       },
//       {
//         name: "周*莉",
//         tag: "肩袖损伤",
//         content:
//           "每次训练都会根据疼痛和活动度调整强度，讲解清楚，居家训练也有配套记录表，体验很好。",
//       },
//     ],
//   },
//   {
//     id: 2,
//     name: "王治疗",
//     avatarText: "王",
//     title: "骨科与运动医学康复师",
//     years: "8 年资历",
//     rating: 4.8,
//     ratingCount: 164,
//     consultCount: "980+",
//     specialty: "脊柱与体态康复",
//     tags: ["颈椎病康复", "脊柱侧弯矫正", "腰肌劳损"],
//     intro: "颈腰椎体态评估与运动康复指导，注重姿势矫正与核心稳定性训练。",
//     ratingStatus: "审核通过",
//     photo: "/images/knowledge/doctor-2.jpg",
//     expertTag: "资深专家",
//     org: "华西运动医学中心 脊柱与体态康复组 | 骨科与运动医学康复师",
//     stats: [
//       { label: "服务患者", value: "1,860+" },
//       { label: "满意度", value: "98.7%" },
//       { label: "治愈重返运动率", value: "90.4%" },
//     ],
//     expertise: [
//       "颈椎病康复",
//       "脊柱侧弯矫正",
//       "腰肌劳损",
//       "体态评估与矫正",
//       "核心稳定训练",
//       "产后骨盆修复",
//     ],
//     bio: "专注脊柱与体态康复 8 年，擅长通过动作筛查定位代偿模式，结合核心稳定与呼吸训练制定个性化矫正方案。",
//     cases: [
//       {
//         title: "久坐办公人群颈肩腰背疼痛综合康复案",
//         tags: ["体态评估", "核心激活", "工位矫正"],
//         desc: "针对圆肩驼背与骨盆前倾进行动作筛查，安排胸椎活动度、肩胛稳定与核心训练，6 周后颈肩疼痛明显缓解。",
//       },
//       {
//         title: "青少年特发性脊柱侧弯早期干预案例",
//         tags: ["侧弯评估", "呼吸训练", "家庭训练"],
//         desc: "结合 Cobb 角变化制定施罗斯呼吸与侧弯特定训练，配合家庭每日训练打卡，3 个月复查侧弯角度稳定未进展。",
//       },
//     ],
//     reviews: [
//       {
//         name: "张*宁",
//         tag: "腰椎间盘突出",
//         content:
//           "评估非常仔细，先纠正了日常坐姿和发力习惯，再逐步加入核心训练，腰疼发作频率明显下降。",
//       },
//       {
//         name: "陈*",
//         tag: "脊柱侧弯",
//         content:
//           "训练动作讲解得很清楚，每次复查都会根据角度变化调整方案，孩子也愿意坚持做家庭训练。",
//       },
//     ],
//   },
//   {
//     id: 3,
//     name: "赵运动",
//     avatarText: "赵",
//     title: "国家级运动康复专家",
//     years: "15 年资历",
//     rating: 5.0,
//     ratingCount: 340,
//     consultCount: "2,100+",
//     specialty: "术后康复",
//     tags: ["术后关节活动", "肌力评估", "体态动作筛查"],
//     intro: "骨科术后功能恢复与运动能力重建，擅长个性化康复方案制定与阶段评估。",
//     ratingStatus: "审核通过",
//     photo: "/images/knowledge/doctor-3.jpg",
//     expertTag: "国家级专家",
//     org: "华西运动医学与关节康复中心 主任 | 国家级运动康复专家",
//     stats: [
//       { label: "服务患者", value: "3,120+" },
//       { label: "满意度", value: "99.2%" },
//       { label: "治愈重返运动率", value: "94.1%" },
//     ],
//     expertise: [
//       "术后关节活动",
//       "肌力评估",
//       "体态动作筛查",
//       "运动表现提升",
//       "重返赛场评估",
//       "个性化康复方案",
//     ],
//     bio: "从事骨科术后康复与运动能力重建 15 年，长期服务专业运动员，擅长以功能测试驱动康复分期与重返赛场决策。",
//     cases: [
//       {
//         title: "肩袖损伤术后 16 周重返投掷运动案例",
//         tags: ["术后6周·被动活动", "术后12周·力量训练", "术后16周·专项训练"],
//         desc: "按照保护期、活动度期与力量期逐步推进，结合肩胛控制与投掷专项训练，16 周后肩关节功能评分恢复至健侧 95%。",
//       },
//       {
//         title: "膝关节镜术后运动能力重建案例",
//         tags: ["关节活动度", "肌力对称性", "跳跃测试"],
//         desc: "以等速肌力与单腿跳跃测试监控恢复进度，12 周时双侧肌力差异缩小至 10% 以内，顺利恢复球类运动。",
//       },
//     ],
//     reviews: [
//       {
//         name: "王*峰",
//         tag: "肩袖损伤术后",
//         content:
//           "每个阶段都有量化指标，什么时候能加负荷说得很清楚，不会盲目冒进，最终恢复效果超出预期。",
//       },
//       {
//         name: "刘*",
//         tag: "膝关节镜术后",
//         content:
//           "康复师经验很丰富，动作细节要求严格，也会结合我的运动项目安排专项训练，重返球场很有信心。",
//       },
//     ],
//   },
// ];

// // 运动记录、不适记录（保留原字段，兼容已有页面）
// export const exerciseRecords = [
//   {
//     id: 1,
//     exerciseType: "慢跑",
//     exerciseDate: "2027-06-01",
//     duration: 30,
//     intensity: "中等",
//     remark: "配速6分/公里",
//   },
//   {
//     id: 2,
//     exerciseType: "股四头肌训练",
//     exerciseDate: "2027-06-02",
//     duration: 20,
//     intensity: "低",
//     remark: "不负重直腿抬高",
//   },
//   {
//     id: 3,
//     exerciseType: "游泳",
//     exerciseDate: "2027-06-04",
//     duration: 45,
//     intensity: "中等",
//     remark: "自由泳",
//   },
// ];

// export const discomfortRecords = [
//   {
//     id: 1,
//     bodyPart: "右膝外侧",
//     description: "跑步后轻微酸胀，休息后缓解",
//     occurTime: "2027-06-01 18:30",
//     severity: "轻度",
//     source: "manual",
//   },
//   {
//     id: 2,
//     bodyPart: "腰部",
//     description: "久坐后僵硬，活动后好转",
//     occurTime: "2027-05-28 10:00",
//     severity: "轻度",
//     source: "manual",
//   },
// ];

// export const helpRequests = [
//   {
//     id: 1,
//     therapistName: "李康复",
//     description: "右膝跑步后不适，希望指导康复训练",
//     status: "serving",
//     statusText: "服务中",
//     authScope: "基本资料、运动记录",
//     createdAt: "2027-06-03 09:20",
//   },
//   {
//     id: 2,
//     therapistName: "王治疗",
//     description: "腰部体态评估",
//     status: "pending",
//     statusText: "待处理",
//     authScope: "基本资料",
//     createdAt: "2027-05-30 14:10",
//   },
//   {
//     id: 3,
//     therapistName: "赵运动",
//     description: "术后康复咨询",
//     status: "completed",
//     statusText: "已完成",
//     authScope: "基本资料、不适记录",
//     createdAt: "2027-05-20 08:00",
//   },
// ];

// export const chatMessages = [
//   {
//     id: 1,
//     sender: "patient",
//     senderName: "张小明",
//     content: "李老师您好，我右膝跑步后有点不舒服。",
//     createdAt: "09:30",
//   },
//   {
//     id: 2,
//     sender: "therapist",
//     senderName: "李康复",
//     content: "您好，请先描述一下具体位置和疼痛程度。",
//     createdAt: "09:32",
//   },
//   {
//     id: 3,
//     sender: "patient",
//     senderName: "张小明",
//     content: "右膝外侧，酸胀感，休息后缓解。",
//     createdAt: "09:33",
//   },
//   {
//     id: 4,
//     sender: "therapist",
//     senderName: "李康复",
//     content: "建议近期减少跑量，做股四头肌等长收缩训练，观察一周。",
//     createdAt: "09:35",
//   },
// ];

// export const guidanceList = [
//   {
//     id: 1,
//     content:
//       "第1周：减少跑量至每周2次，每次不超过20分钟；每日做股四头肌等长收缩3组×15次。",
//     createdAt: "2027-06-04 10:00",
//   },
// ];

// export const stageSummaries = [
//   {
//     id: 1,
//     period: "2027-05-01 ~ 2027-05-31",
//     content:
//       "本月慢跑12次，累计运动时长约420分钟；记录到右膝外侧轻度不适2次，休息后可缓解。建议关注跑量与强度。",
//     createdAt: "2027-06-01 09:00",
//   },
// ];

// // 知识库文档（患者端列表卡片 + 详情页结构）
// export const knowledgeDocs = [
//   {
//     id: 1,
//     title: "常见膝关节韧带损伤早期康复训练指南",
//     category: "运动损伤",
//     bodyPart: "膝关节",
//     status: "success",
//     enabled: true,
//     updatedAt: "2026-10-12",
//     readCount: 3200,
//     likeCount: 248,
//     cover: "/images/knowledge/detail-2.jpg",
//     author: "张建国",
//     authorTitle: "主任医师 · 华西运动医学中心 · 关节镜与运动康复专家",
//     reviewTime: "2026-10-12",
//     readTime: "8 分钟",
//     collectCount: 428,
//     summary:
//       "膝关节韧带损伤后的康复应遵循保护、消肿、逐步负重与渐进训练的原则。本文按术后分期梳理踝泵、股四头肌激活与负重训练要点，帮助患者在安全范围内恢复关节活动度与肌力。",
//     stages: [
//       {
//         nav: "一、术后 0-2 周 · 早期消肿",
//         title: "第一阶段：术后 0-2 周 · 早期消肿与关节活动度训练",
//         image: "/images/knowledge/detail-2.jpg",
//         items: [
//           {
//             name: "踝泵运动",
//             en: "Ankle Pumps",
//             desc: "频率：每小时 20-30 次 | 目的：促进下肢血液循环，预防血栓",
//           },
//           {
//             name: "股四头肌等长收缩",
//             en: "Quad Sets",
//             desc: "组数：3 组 × 15 次，每次保持 5-10 秒 | 目的：激活大腿前侧肌群",
//           },
//           {
//             name: "膝关节滑床屈曲练习",
//             en: "Heel Slides",
//             desc: "角度：0° - 90° 逐渐推进，每次保持 5 秒",
//           },
//         ],
//       },
//       {
//         nav: "二、术后 3-6 周 · 肌力强化",
//         title: "第二阶段：术后 3-6 周 · 渐进式负重与肌力强化",
//         cards: [
//           {
//             name: "直腿抬高训练",
//             en: "Straight Leg Raise",
//             desc: "3 组 × 10 次，持相控制",
//             image: "/images/knowledge/detail-2.jpg",
//           },
//           {
//             name: "微蹲与靠墙静蹲",
//             en: "Mini Wall Squats",
//             desc: "3 组 × 15 次，保持核心稳定",
//             image: "/images/knowledge/detail-3.jpg",
//           },
//         ],
//       },
//       {
//         nav: "三、术后 7-12 周 · 步态与进阶",
//         title: "第三阶段：术后 7-12 周 · 步态与专项进阶",
//         body: "在无痛前提下逐步恢复完整步态，加入上下台阶、单腿平衡与低强度跑跳准备训练；每次训练后观察关节肿胀与疼痛反应，必要时下调训练负荷。",
//       },
//     ],
//     warnings: [
//       "严禁术后早期过度屈曲（如无医嘱切勿强行超过 90°）",
//       "避免患肢长期下垂或负重，下地行走需严格佩戴支具",
//       "训练若引起肿胀或疼痛加重，应立即冰敷 15-20 分钟并暂停训练",
//       "如出现伤口红肿、发热或异常疼痛，请立即复诊",
//     ],
//   },
//   {
//     id: 2,
//     title: "跑后全身拉伸放松全图解与误区规避",
//     category: "拉伸康复",
//     bodyPart: "全身",
//     status: "success",
//     enabled: true,
//     updatedAt: "2026-10-10",
//     readCount: 2100,
//     likeCount: 192,
//     cover: "/images/knowledge/cover-1.jpg",
//     author: "李明",
//     authorTitle: "资深康复治疗师 · 运动损伤与术后步态矫正",
//     reviewTime: "2026-10-10",
//     readTime: "6 分钟",
//     collectCount: 356,
//     summary:
//       "跑步结束后 10 分钟是放松的黄金窗口。本文图解股四头肌、腘绳肌、小腿与髂腰肌的拉伸方法，并梳理常见的错误动作与规避方式，帮助跑者降低损伤风险。",
//     stages: [
//       {
//         nav: "一、跑后 0-10 分钟 · 下肢放松",
//         title: "第一阶段：跑后 0-10 分钟 · 下肢放松与筋膜梳理",
//         image: "/images/knowledge/cover-1.jpg",
//         items: [
//           {
//             name: "站姿股四头肌拉伸",
//             en: "Standing Quad Stretch",
//             desc: "每侧 30 秒 × 2 组 | 目的：放松大腿前侧，缓解膝前压力",
//           },
//           {
//             name: "靠墙小腿拉伸",
//             en: "Wall Calf Stretch",
//             desc: "每侧 30 秒 × 2 组 | 目的：改善踝背伸活动度",
//           },
//           {
//             name: "坐姿腘绳肌拉伸",
//             en: "Seated Hamstring Stretch",
//             desc: "每侧 30 秒 × 2 组 | 目的：缓解大腿后侧紧张",
//           },
//         ],
//       },
//       {
//         nav: "二、睡前 10 分钟 · 髋部放松",
//         title: "第二阶段：睡前 10 分钟 · 髋部与腰背放松",
//         cards: [
//           {
//             name: "鸽子式髋部拉伸",
//             en: "Pigeon Pose",
//             desc: "每侧 45 秒 × 2 组",
//             image: "/images/knowledge/detail-3.jpg",
//           },
//           {
//             name: "猫牛式脊柱放松",
//             en: "Cat-Cow",
//             desc: "10 次 × 2 组，配合呼吸",
//             image: "/images/knowledge/cover-5.jpg",
//           },
//         ],
//       },
//       {
//         nav: "三、常见误区与规避",
//         title: "第三阶段：常见拉伸误区与规避",
//         body: "拉伸应以轻微牵拉感为度，避免弹震式拉伸与憋气；跑后先慢走 3-5 分钟降低心率，再进行静态拉伸，每个动作保持 30 秒左右。",
//       },
//     ],
//     warnings: [
//       "避免弹震式拉伸，以免引发肌肉保护性收缩",
//       "拉伸时出现刺痛或关节不适，应立即停止",
//       "跑后先慢走降心率，再开始静态拉伸",
//       "同一肌群单次静态拉伸不建议超过 60 秒",
//     ],
//   },
//   {
//     id: 3,
//     title: "肩袖损伤术后1-4周关节活动度恢复要点",
//     category: "术后康复",
//     bodyPart: "肩关节",
//     status: "success",
//     enabled: true,
//     updatedAt: "2026-10-08",
//     readCount: 4500,
//     likeCount: 315,
//     cover: "/images/knowledge/cover-2.jpg",
//     author: "赵运动",
//     authorTitle: "国家级运动康复专家 · 骨科术后功能重建",
//     reviewTime: "2026-10-08",
//     readTime: "7 分钟",
//     collectCount: 512,
//     summary:
//       "肩袖修复术后的早期康复以保护修复组织为前提。本文梳理术后 1-4 周的被动活动、肩胛稳定训练，以及逐步过渡到辅助主动活动的安排。",
//     stages: [
//       {
//         nav: "一、术后 0-2 周 · 保护期",
//         title: "第一阶段：术后 0-2 周 · 保护期被动活动",
//         image: "/images/knowledge/cover-2.jpg",
//         items: [
//           {
//             name: "钟摆运动",
//             en: "Pendulum Exercise",
//             desc: "每天 3-4 组，每组 30 秒 | 目的：维持关节活动，减轻疼痛",
//           },
//           {
//             name: "肘腕主动活动",
//             en: "Elbow & Wrist ROM",
//             desc: "每天 2 组，每组 10-15 次 | 目的：预防远端关节僵硬",
//           },
//           {
//             name: "肩胛稳定性训练",
//             en: "Scapular Setting",
//             desc: "每天 3 组，每组 10 次 | 目的：激活肩胛周围肌群",
//           },
//         ],
//       },
//       {
//         nav: "二、术后 2-4 周 · 辅助主动",
//         title: "第二阶段：术后 2-4 周 · 辅助主动活动",
//         cards: [
//           {
//             name: "滑轮辅助前屈",
//             en: "Pulley Flexion",
//             desc: "3 组 × 10 次，控制在无痛范围",
//             image: "/images/knowledge/detail-3.jpg",
//           },
//           {
//             name: "弹力带外旋训练",
//             en: "Band External Rotation",
//             desc: "3 组 × 12 次，肘贴身体",
//             image: "/images/knowledge/cover-5.jpg",
//           },
//         ],
//       },
//       {
//         nav: "三、术后 4 周后 · 主动活动",
//         title: "第三阶段：术后 4 周后 · 主动活动与轻负荷",
//         body: "在康复师评估后逐步增加主动前屈、外展角度，并加入轻负荷肩袖训练；训练中出现夜间痛或活动度倒退时应及时复诊。",
//       },
//     ],
//     warnings: [
//       "保护期内避免主动抬肩与提重物",
//       "禁止他人强行被动牵拉患侧肩关节",
//       "训练后疼痛持续超过 2 小时应减少训练量",
//       "如出现发热、伤口渗液，请立即就医",
//     ],
//   },
//   {
//     id: 4,
//     title: "核心稳定性训练在常见运动损伤预防中的应用",
//     category: "科学训练",
//     bodyPart: "腰部",
//     status: "success",
//     enabled: true,
//     updatedAt: "2026-10-05",
//     readCount: 1800,
//     likeCount: 140,
//     cover: "/images/knowledge/cover-3.jpg",
//     author: "王治疗",
//     authorTitle: "骨科与运动医学康复师 · 脊柱与体态康复",
//     reviewTime: "2026-10-05",
//     readTime: "6 分钟",
//     collectCount: 286,
//     summary:
//       "核心稳定性是运动链传导的基础。本文从腹式呼吸、死虫式到平板支撑，分阶段介绍适合运动人群的核心训练安排，帮助预防腰背与下肢损伤。",
//     stages: [
//       {
//         nav: "一、第 1-2 周 · 深层激活",
//         title: "第一阶段：第 1-2 周 · 呼吸与深层核心激活",
//         image: "/images/knowledge/cover-3.jpg",
//         items: [
//           {
//             name: "腹式呼吸训练",
//             en: "Diaphragmatic Breathing",
//             desc: "每天 2 组，每组 10 次 | 目的：激活膈肌与腹横肌",
//           },
//           {
//             name: "死虫式",
//             en: "Dead Bug",
//             desc: "3 组 × 8 次/侧 | 目的：建立躯干抗伸展控制",
//           },
//           {
//             name: "鸟狗式",
//             en: "Bird Dog",
//             desc: "3 组 × 8 次/侧 | 目的：训练躯干抗旋转能力",
//           },
//         ],
//       },
//       {
//         nav: "二、第 3-4 周 · 抗伸展与抗旋转",
//         title: "第二阶段：第 3-4 周 · 抗伸展与抗旋转",
//         cards: [
//           {
//             name: "平板支撑",
//             en: "Front Plank",
//             desc: "3 组 × 30 秒，保持骨盆中立",
//             image: "/images/knowledge/detail-3.jpg",
//           },
//           {
//             name: "侧桥支撑",
//             en: "Side Plank",
//             desc: "3 组 × 20 秒/侧，身体成直线",
//             image: "/images/knowledge/cover-5.jpg",
//           },
//         ],
//       },
//       {
//         nav: "三、进阶与负荷安排",
//         title: "第三阶段：进阶训练与负荷安排",
//         body: "基础动作稳定后，可加入不稳定平面与动态抗旋转训练；每周安排 2-3 次，与其他力量训练间隔进行，注意动作质量优先于次数。",
//       },
//     ],
//     warnings: [
//       "训练时避免憋气，保持自然呼吸",
//       "腰部出现刺痛或下肢放射痛应立即停止",
//       "平板支撑塌腰时应缩短时间或降低难度",
//       "核心训练应与有氧、力量训练合理搭配",
//     ],
//   },
//   {
//     id: 5,
//     title: "习惯性踝关节扭伤渐进式本体感觉训练方案",
//     category: "运动损伤",
//     bodyPart: "踝关节",
//     status: "success",
//     enabled: true,
//     updatedAt: "2026-10-02",
//     readCount: 1300,
//     likeCount: 112,
//     cover: "/images/knowledge/cover-6.jpg",
//     author: "陈明",
//     authorTitle: "康复治疗师 · 足踝与下肢运动康复",
//     reviewTime: "2026-10-02",
//     readTime: "5 分钟",
//     collectCount: 198,
//     summary:
//       "习惯性踝关节扭伤的关键问题在于本体感觉与稳定性不足。本文给出从踝泵、字母操到单脚站立与平衡垫训练的渐进方案。",
//     stages: [
//       {
//         nav: "一、伤后 1-2 周 · 消肿与活动度",
//         title: "第一阶段：伤后 1-2 周 · 消肿与活动度恢复",
//         image: "/images/knowledge/cover-6.jpg",
//         items: [
//           {
//             name: "踝泵运动",
//             en: "Ankle Pumps",
//             desc: "每小时 20 次 | 目的：促进肿胀消退",
//           },
//           {
//             name: "踝关节字母操",
//             en: "Ankle Alphabet",
//             desc: "每天 2 组，用脚尖写出 26 个字母 | 目的：恢复多方向活动度",
//           },
//           {
//             name: "弹力带背伸训练",
//             en: "Band Dorsiflexion",
//             desc: "3 组 × 15 次，缓慢回放 | 目的：激活胫前肌",
//           },
//         ],
//       },
//       {
//         nav: "二、伤后 2-4 周 · 平衡与本体感觉",
//         title: "第二阶段：伤后 2-4 周 · 平衡与本体感觉",
//         cards: [
//           {
//             name: "单脚站立",
//             en: "Single Leg Stance",
//             desc: "3 组 × 30 秒/侧，逐步闭眼",
//             image: "/images/knowledge/detail-3.jpg",
//           },
//           {
//             name: "平衡垫进阶",
//             en: "Balance Pad Training",
//             desc: "3 组 × 30 秒，保持稳定",
//             image: "/images/knowledge/cover-5.jpg",
//           },
//         ],
//       },
//       {
//         nav: "三、重返运动前评估",
//         title: "第三阶段：重返运动前的评估标准",
//         body: "无痛完成单脚提踵 20 次、单脚跳落地稳定、变向跑无恐惧感后，方可逐步恢复球类与跑跳运动，必要时佩戴护踝过渡。",
//       },
//     ],
//     warnings: [
//       "急性期避免热敷与揉搓肿胀部位",
//       "平衡训练需在安全环境进行，防止再次扭伤",
//       "训练后肿胀加重应减少负重并抬高患肢",
//       "反复扭伤建议进行影像学评估排除韧带损伤",
//     ],
//   },
//   {
//     id: 6,
//     title: "前交叉韧带(ACL)重建术后步态恢复指南",
//     category: "术后康复",
//     bodyPart: "膝关节",
//     status: "success",
//     enabled: true,
//     updatedAt: "2026-09-28",
//     readCount: 4200,
//     likeCount: 420,
//     cover: "/images/knowledge/detail-3.jpg",
//     author: "张建国",
//     authorTitle: "主任医师 · 华西运动医学中心 · 关节镜与运动康复专家",
//     reviewTime: "2026-09-28",
//     readTime: "9 分钟",
//     collectCount: 605,
//     summary:
//       "ACL 重建术后的步态恢复目标是双侧对称负重与自然步幅。本文按阶段介绍负重训练、步态矫正与常见代偿的识别方法。",
//     stages: [
//       {
//         nav: "一、术后 0-4 周 · 负重与步态基础",
//         title: "第一阶段：术后 0-4 周 · 负重与步态基础",
//         image: "/images/knowledge/detail-3.jpg",
//         items: [
//           {
//             name: "足跟滑动",
//             en: "Heel Slides",
//             desc: "3 组 × 15 次 | 目的：恢复膝关节屈曲活动度",
//           },
//           {
//             name: "直腿抬高",
//             en: "Straight Leg Raise",
//             desc: "3 组 × 10 次 | 目的：维持股四头肌力量",
//           },
//           {
//             name: "镜前重心转移",
//             en: "Weight Shift",
//             desc: "2 组 × 10 次/侧 | 目的：建立对称负重感知",
//           },
//         ],
//       },
//       {
//         nav: "二、术后 4-8 周 · 步态矫正",
//         title: "第二阶段：术后 4-8 周 · 步态矫正与肌力",
//         cards: [
//           {
//             name: "台阶训练",
//             en: "Step Training",
//             desc: "3 组 × 10 次，控制离心",
//             image: "/images/knowledge/detail-2.jpg",
//           },
//           {
//             name: "靠墙静蹲",
//             en: "Wall Sit",
//             desc: "3 组 × 30 秒，膝盖对齐脚尖",
//             image: "/images/knowledge/cover-3.jpg",
//           },
//         ],
//       },
//       {
//         nav: "三、术后 8-12 周 · 跑跳准备",
//         title: "第三阶段：术后 8-12 周 · 跑跳准备",
//         body: "在步态对称、单腿蹲稳定后，可开始直线慢跑与低强度弹跳训练；跑量增加应遵循每周不超过 10% 的原则。",
//       },
//     ],
//     warnings: [
//       "术后早期避免膝关节主动过伸与急停急转",
//       "行走时避免长期依赖健侧代偿",
//       "出现关节明显肿胀或打软腿应立即复诊",
//       "重返跑跳运动前需通过康复师功能评估",
//     ],
//   },
// ];

// // 知识库分类筛选
// export const knowledgeCategories = [
//   "全部",
//   "运动损伤",
//   "拉伸康复",
//   "术后康复",
//   "科学训练",
//   "日常保养",
// ];

// AI 咨询历史会话
export const aiSessions = [
  {
    id: 1,
    title: "膝关节康复咨询",
    time: "2027-06-05",
    last: "根据描述建议减少跑量，观察一周。",
  },
  {
    id: 2,
    title: "跑步后小腿酸胀",
    time: "2027-06-02",
    last: "注意运动后拉伸与休息。",
  },
  {
    id: 3,
    title: "康复训练计划",
    time: "2027-05-28",
    last: "已生成阶段性训练建议。",
  },
];

// AI 症状信息提取（结构化特征）
export const symptomTags = {
  parts: "右膝",
  painLevel: "6/10",
  duration: "3 天",
  trigger: "10km 长跑",
  tenderArea: "外侧及髌骨下方",
  accompany: "弯曲受限 / 上下坡痛",
  possibleDiagnosis: "髌腱炎 / 髌股关节综合征",
  tests: ["磁共振成像（MRI）检查", "髌骨研磨及挤压试验", "步态与肌力评估"],
};

// [冗余清理 2026-12-22] 以下演示导出无引用，已逐行注释。
// export const auditApplications = [
//   {
//     id: 1,
//     name: "孙康",
//     specialty: "运动损伤康复",
//     title: "康复治疗师",
//     submitAt: "2027-06-05 10:30",
//     status: "pending",
//   },
//   {
//     id: 2,
//     name: "周复",
//     specialty: "术后康复",
//     title: "主管康复师",
//     submitAt: "2027-06-04 15:20",
//     status: "pending",
//   },
// ];

// export const adminUsers = [
//   {
//     id: 1,
//     username: "admin",
//     realName: "系统管理员",
//     role: "admin",
//     enabled: 1,
//   },
//   {
//     id: 2,
//     username: "patient01",
//     realName: "张小明",
//     role: "patient",
//     enabled: 1,
//   },
//   {
//     id: 3,
//     username: "therapist01",
//     realName: "李康复",
//     role: "therapist",
//     enabled: 1,
//   },
//   {
//     id: 4,
//     username: "therapist02",
//     realName: "王治疗",
//     role: "therapist",
//     enabled: 1,
//   },
// ];

// export const stats = {
//   patient: { records: 5, requests: 3, aiSessions: 8, summaries: 1 },
//   therapist: { pending: 2, serving: 1, completed: 6, patients: 4 },
//   admin: { users: 4, therapists: 2, requests: 3, docs: 3, audits: 2 },
// };

// // 康复记录台账时间轴（C 端展示，按时间倒序）
// export const rehabTimeline = [
//   {
//     id: 1,
//     time: "09-15 09:15",
//     type: "不适",
//     typeClass: "discomfort",
//     title: "不适记录（AI 辅助标记）",
//     vas: 3,
//     content:
//       "选择髌腱区域疼痛（VAS 3/9），伴轻度发热感，下楼梯时明显，持续约20分钟。",
//     tags: ["髌腱炎", "运动加载"],
//     aiMarked: true,
//     confirmed: true,
//   },
//   {
//     id: 2,
//     time: "昨天 16:20",
//     type: "运动",
//     typeClass: "exercise",
//     title: "运动记录",
//     vas: 2,
//     content:
//       "膝关节功能强化训练 - 俯卧腿弯举（3组×15次）、健腿静蹲（3组×45秒）、弹力带侧向行走（3组×12次）。",
//     tags: ["肌力训练"],
//     aiMarked: false,
//     confirmed: true,
//   },
//   {
//     id: 3,
//     time: "12-14 19:20",
//     type: "不适",
//     typeClass: "discomfort",
//     title: "不适记录（AI 辅助标记）",
//     vas: 2,
//     content: "膝盖关节僵硬（持续约15分钟），轻微运动后好转，轻微单痛。",
//     tags: ["关节僵硬"],
//     aiMarked: true,
//     confirmed: false,
//   },
//   {
//     id: 4,
//     time: "12-15 10:30",
//     type: "运动",
//     typeClass: "exercise",
//     title: "运动记录",
//     vas: 1,
//     content:
//       "平衡本体感觉训练（3组×30秒），直线向前行走（20米×3次），桥式、侧卧髋外展，本体感觉稳定。",
//     tags: ["平衡训练"],
//     aiMarked: false,
//     confirmed: true,
//   },
// ];

// // 阶段恢复趋势（SVG 折线图示意数据）
// export const recoveryTrend = [
//   { week: "第1周", value: 52 },
//   { week: "第2周", value: 61 },
//   { week: "第3周", value: 58 },
//   { week: "第4周", value: 70 },
//   { week: "第5周", value: 74 },
//   { week: "第6周", value: 78 },
// ];

// // 阶段康复摘要指标
// export const summaryMetrics = [
//   { label: "当前恢复进度", value: "78%", hint: "较上周 +4%" },
//   { label: "今日完成率", value: "85%", hint: "计划 4 项 / 完成 3 项" },
//   { label: "累计训练", value: "24 天", hint: "连续打卡 12 天" },
//   { label: "关节活动度", value: "+15°", hint: "达 125°" },
// ];

// // 康复师指导建议（阶段方案）
// export const therapistAdvice = {
//   therapist: "陈明",
//   title: "主任医师 / 资深运动康复师",
//   rating: 5,
//   tags: ["运动医学", "关节镜与运动康复"],
//   updatedAt: "2026-12-15",
//   items: [
//     "踝关节屈伸训练：每日 2 组、每组 15 次，配合中立位弹力带",
//     "冰敷与消肿：单次运动训练后冰敷 12-15 分钟，抬高患肢",
//     "负重控制：患肢逐渐负重至 70%，避免剧烈旋转及深蹲",
//     "步态优化：行走时注意膝关节发力线平衡，避免跛行代偿",
//   ],
//   frequency: "每周 5 次，每次 30-45 分钟",
//   checkin: "本周打卡 4/5 天",
// };

// // 个人中心：患者基本信息
// export const patientProfile = {
//   avatarText: "张",
//   realName: "张小明",
//   injury: "右膝前交叉韧带重建术后 (ACL Reconstruction)",
//   goal: "恢复右膝关节全范围活动度，重锻股四头肌力量，逐步过渡到日常慢跑与动态平衡训练（目标周期：第8-12周）",
//   phone: "138 0013 8000",
// };

// // 个人中心：伤病部位可选项
// export const injuryOptions = [
//   "右膝前交叉韧带重建术后 (ACL Reconstruction)",
//   "左膝半月板修复术后 (Meniscus Repair)",
//   "踝关节外侧韧带损伤 (Ankle Sprain)",
//   "肩袖损伤修复术后 (Rotator Cuff Repair)",
//   "腰椎间盘突出 (Lumbar Disc Herniation)",
// ];

// // 个人中心：阶段康复摘要
// export const stageReport = {
//   stageTitle: "第3阶段：力量重建与功能恢复",
//   period: "评估周期：2026-11-01 至 2026-11-30",
//   score: 88,
//   scoreLevel: "良好",
//   scoreDelta: "+5.2 分（较上阶段提升）",
//   week: "第8周",
//   progress: "84%",
//   conclusion: "功能恢复进展良好",
//   vas: "2/10（轻度）",
//   trend: {
//     weeks: ["W1", "W2", "W3", "W4", "W5", "W6", "W7", "W8"],
//     vas: [6.2, 6.2, 6.3, 3.5, 2.4, 2.4, 2.5, 2.0],
//     rom: [90, 90, 95, 105, 115, 125, 125, 125],
//   },
//   training: [
//     { name: "力量耐力训练 (Strength & Endurance)", percent: 92, detail: "92% (12/13次)" },
//     { name: "关节活动度练习 (ROM Exercises)", percent: 96, detail: "96% (24/25次)" },
//     { name: "本体感觉与平衡训练 (Proprioception)", percent: 85, detail: "85% (17/20次)" },
//     { name: "神经肌肉控制训练 (Neuromuscular Control)", percent: 78, detail: "78% (14/18次)" },
//   ],
//   advice:
//     "右膝关节活动度已达 125°，股四头肌肌力恢复至健侧 75%。下阶段建议加强单腿离心力量与动态稳定性练习。",
// };
