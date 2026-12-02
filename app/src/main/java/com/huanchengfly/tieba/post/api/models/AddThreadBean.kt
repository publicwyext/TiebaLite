package com.huanchengfly.tieba.post.api.models

import com.google.gson.annotations.SerializedName

/**
 * 发表主题帖（c/c/thread/add）返回
 *
 * 老协议端点对新/旧两代响应字段做兼容：
 * 新式 {"error_code":"0","error_msg":"","tid":"..."}，
 * 旧式 {"no":0,"error":"","tid":"..."}
 */
data class AddThreadBean(
    @SerializedName("error_code")
    val errorCode: String = "",
    @SerializedName("error_msg")
    val errorMsg: String = "",
    @SerializedName("show_html")
    val showHtml: String = "",
    val tid: String = "",
    val no: String = "",
    val error: String = "",
    val msg: String = ""
)
