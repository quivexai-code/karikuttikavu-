package com.example.util

import com.example.data.model.CustomRoleDefinition
import com.example.data.model.DynamicFormField
import com.example.data.model.TempleAppConfig
import org.json.JSONArray
import org.json.JSONObject

object ConfigJsonSerializer {

    fun toJson(config: TempleAppConfig): String {
        val root = JSONObject()
        root.put("version", config.version)
        root.put("templeNameEn", config.templeNameEn)
        root.put("templeNameMl", config.templeNameMl)
        root.put("templeAddress", config.templeAddress)
        root.put("themePreset", config.themePreset)
        root.put("defaultDarkMode", config.defaultDarkMode)
        root.put("enabledModules", JSONArray(config.enabledModules))
        root.put("adminTabOrder", JSONArray(config.adminTabOrder))
        root.put("memberTabOrder", JSONArray(config.memberTabOrder))
        root.put("dashboardWidgetOrder", JSONArray(config.dashboardWidgetOrder))
        root.put("customRoles", JSONArray().apply {
            config.customRoles.forEach { role ->
                put(
                    JSONObject()
                        .put("roleId", role.roleId)
                        .put("roleName", role.roleName)
                        .put("roleNameMl", role.roleNameMl)
                        .put("permissions", JSONArray(role.permissions))
                )
            }
        })
        root.put("dynamicFields", JSONArray().apply {
            config.dynamicFields.forEach { f ->
                put(
                    JSONObject()
                        .put("fieldId", f.fieldId)
                        .put("formTarget", f.formTarget)
                        .put("labelEn", f.labelEn)
                        .put("labelMl", f.labelMl)
                        .put("fieldType", f.fieldType)
                        .put("optionsCsv", f.optionsCsv)
                        .put("required", f.required)
                        .put("minLength", f.minLength)
                        .put("conditionKey", f.conditionKey)
                        .put("conditionValue", f.conditionValue)
                )
            }
        })
        root.put("receiptHeaderEn", config.receiptHeaderEn)
        root.put("receiptHeaderMl", config.receiptHeaderMl)
        root.put("receiptFooterEn", config.receiptFooterEn)
        root.put("receiptFooterMl", config.receiptFooterMl)
        root.put("showQrOnReceipt", config.showQrOnReceipt)
        root.put("reminderTemplateEn", config.reminderTemplateEn)
        root.put("reminderTemplateMl", config.reminderTemplateMl)
        root.put("drawTemplateEn", config.drawTemplateEn)
        root.put("drawTemplateMl", config.drawTemplateMl)
        root.put("defaultGraceDays", config.defaultGraceDays)
        root.put("defaultLateFeeAmount", config.defaultLateFeeAmount)
        root.put("makerCheckerThreshold", config.makerCheckerThreshold)
        root.put("requireMakerCheckerForPayout", config.requireMakerCheckerForPayout)
        root.put("requireMakerCheckerForReconcile", config.requireMakerCheckerForReconcile)
        root.put("labelOverridesEn", JSONObject(config.labelOverridesEn))
        root.put("labelOverridesMl", JSONObject(config.labelOverridesMl))
        root.put("changeNote", config.changeNote)
        return root.toString()
    }

    fun fromJson(json: String): TempleAppConfig? = runCatching {
        val obj = JSONObject(json)
        val defaults = TempleAppConfig()
        fun readStringList(key: String, fallback: List<String>): List<String> {
            val arr = obj.optJSONArray(key) ?: return fallback
            return (0 until arr.length()).map { arr.optString(it) }.filter { it.isNotBlank() }
        }
        fun readStringMap(key: String): Map<String, String> {
            val m = obj.optJSONObject(key) ?: return emptyMap()
            val out = mutableMapOf<String, String>()
            m.keys().forEach { k -> out[k] = m.optString(k) }
            return out
        }

        val rolesArr = obj.optJSONArray("customRoles")
        val roles = if (rolesArr == null) defaults.customRoles else (0 until rolesArr.length()).map { idx ->
            val r = rolesArr.getJSONObject(idx)
            val permsArr = r.optJSONArray("permissions")
            val perms = if (permsArr == null) emptyList() else (0 until permsArr.length()).map { permsArr.optString(it) }
            CustomRoleDefinition(
                roleId = r.optString("roleId"),
                roleName = r.optString("roleName"),
                roleNameMl = r.optString("roleNameMl"),
                permissions = perms
            )
        }

        val fieldsArr = obj.optJSONArray("dynamicFields")
        val fields = if (fieldsArr == null) defaults.dynamicFields else (0 until fieldsArr.length()).map { idx ->
            val f = fieldsArr.getJSONObject(idx)
            DynamicFormField(
                fieldId = f.optString("fieldId"),
                formTarget = f.optString("formTarget", "member_registration"),
                labelEn = f.optString("labelEn"),
                labelMl = f.optString("labelMl"),
                fieldType = f.optString("fieldType", "text"),
                optionsCsv = f.optString("optionsCsv"),
                required = f.optBoolean("required", false),
                minLength = f.optLong("minLength", 0L),
                conditionKey = f.optString("conditionKey"),
                conditionValue = f.optString("conditionValue")
            )
        }

        TempleAppConfig(
            id = "live",
            version = obj.optLong("version", 1L),
            templeNameEn = obj.optString("templeNameEn", defaults.templeNameEn),
            templeNameMl = obj.optString("templeNameMl", defaults.templeNameMl),
            templeAddress = obj.optString("templeAddress", defaults.templeAddress),
            themePreset = obj.optString("themePreset", defaults.themePreset),
            defaultDarkMode = obj.optBoolean("defaultDarkMode", defaults.defaultDarkMode),
            enabledModules = readStringList("enabledModules", defaults.enabledModules),
            adminTabOrder = readStringList("adminTabOrder", defaults.adminTabOrder),
            memberTabOrder = readStringList("memberTabOrder", defaults.memberTabOrder),
            dashboardWidgetOrder = readStringList("dashboardWidgetOrder", defaults.dashboardWidgetOrder),
            customRoles = roles,
            dynamicFields = fields,
            receiptHeaderEn = obj.optString("receiptHeaderEn", defaults.receiptHeaderEn),
            receiptHeaderMl = obj.optString("receiptHeaderMl", defaults.receiptHeaderMl),
            receiptFooterEn = obj.optString("receiptFooterEn", defaults.receiptFooterEn),
            receiptFooterMl = obj.optString("receiptFooterMl", defaults.receiptFooterMl),
            showQrOnReceipt = obj.optBoolean("showQrOnReceipt", defaults.showQrOnReceipt),
            reminderTemplateEn = obj.optString("reminderTemplateEn", defaults.reminderTemplateEn),
            reminderTemplateMl = obj.optString("reminderTemplateMl", defaults.reminderTemplateMl),
            drawTemplateEn = obj.optString("drawTemplateEn", defaults.drawTemplateEn),
            drawTemplateMl = obj.optString("drawTemplateMl", defaults.drawTemplateMl),
            defaultGraceDays = obj.optLong("defaultGraceDays", defaults.defaultGraceDays),
            defaultLateFeeAmount = obj.optLong("defaultLateFeeAmount", defaults.defaultLateFeeAmount),
            makerCheckerThreshold = obj.optLong("makerCheckerThreshold", defaults.makerCheckerThreshold),
            requireMakerCheckerForPayout = obj.optBoolean("requireMakerCheckerForPayout", false),
            requireMakerCheckerForReconcile = obj.optBoolean("requireMakerCheckerForReconcile", false),
            labelOverridesEn = readStringMap("labelOverridesEn"),
            labelOverridesMl = readStringMap("labelOverridesMl"),
            changeNote = obj.optString("changeNote", "Restored configuration")
        )
    }.getOrNull()
}
