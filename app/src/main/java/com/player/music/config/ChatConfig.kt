package com.player.music.config

/**
 * AI 聊天相关配置（对应 uni-app 端 common/constant.ts）
 */
object ChatConfig {
    /** 企业 ID：getModelList 接口必传（与 uni-app 端 COMPANY_ID 一致） */
    const val COMPANY_ID = "99e1428abccb11f1a63efea5404fce1b"

    /** 智能体对话路径（HTTP 流式 POST，响应 text/plain，结尾带 [completed]） */
    const val AGENT_CHAT_PATH = "/service/agent/chat"

    /** 智能体租户 ID（后端固定为 music） */
    const val TENANT_ID = "music"

    /** 流式结束标记 */
    const val COMPLETED_MARKER = "[completed]"

    /** 会话列表每页条数 */
    const val PAGE_SIZE = 10

    /** 会话详情每页条数（服务端默认 20，最大 100） */
    const val DETAIL_PAGE_SIZE = 20
}
