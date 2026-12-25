package com.omnilauncher.app.data.model

import com.omnilauncher.app.data.local.entity.FolderEntity

data class FolderWithApps(
    val folder: FolderEntity,
    val appKeys: List<String>
)
