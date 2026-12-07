# PROJECT ARENA (V0.1)

原生 Android（Kotlin + Jetpack Compose）輕量對局輔助工具，專為低記憶體佔用與離線本地運行設計。

## 核心功能
- **Liquid Glass 深色介面**：低功耗深色液態玻璃風格 UI
- **對局計時器**：開始／暫停／±5 秒微調／自動恢復計時狀態
- **Buff 與大型物件提醒**：紅藍 Buff（90s）、魔龍與凱撒（180s）倒數與震動預警
- **敵方消失 (MIA) 手動追蹤**：五路快速標記、15 秒警戒倒數與對局時間軸紀錄
- **本地戰績紀錄**：完全離線儲存於裝置本機，無須登入或雲端同步

## 透過 GitHub Actions 自動編譯 APK
1. 將本專案所有檔案（包含隱藏資料夾 `.github/`）上傳至你的 GitHub Repository。
2. 切換到上方 **Actions** 分頁，等待 `Build PROJECT ARENA APK` 出現綠色勾勾。
3. 點擊該次執行紀錄，滑到最下方 **Artifacts** 下載 `PROJECT-ARENA-v0.1.0-APKs`。
4. 解壓縮後將 `PROJECT-ARENA-v0.1.0-arm64-optimized.apk` 傳到手機安裝即可。
