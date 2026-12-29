# DualWork — Quản lý Hồ sơ công việc (Work Profile) cho Android

**DualWork** là ứng dụng Android native (Kotlin, Jetpack Compose, Material 3, `minSdk 26`, `targetSdk 35`) giúp tạo và quản lý **Hồ sơ công việc (Work Profile)** bằng API chính thức **`DevicePolicyManager`** của Android — **không cần root, không cần Shizuku, không cần Wi-Fi hay ADB sau khi thiết lập**.

DualWork tổng hợp những tính năng tốt nhất từ **Island**, **Insular** và **Shelter**, đồng thời giữ nguyên tối đa các tính năng gốc của điện thoại (Camera, thông báo, sinh trắc học, Bluetooth, định vị, bàn phím, cuộc gọi/SMS, clipboard hai chiều...).

---

## Tính năng chính

| Nhóm tính năng | Chi tiết | Cảm hứng tối ưu |
| --- | --- | --- |
| **Tạo & Nhận diện Hồ sơ** | `DeviceAdminReceiver`, hỗ trợ đầy đủ luồng Android 12+ (`GET_PROVISIONING_MODE`, `ADMIN_POLICY_COMPLIANCE`), tự nhận diện `isProfileOwnerApp`, tự bật `setProfileEnabled()` và đặt tên **"Công việc"** | Island / Shelter |
| **Giữ nguyên tính năng gốc** | Không bật các hạn chế `DISALLOW_*` không cần thiết (`DISALLOW_CROSS_PROFILE_COPY_PASTE`, `DISALLOW_SHARE_INTO_MANAGED_PROFILE`, `DISALLOW_BLUETOOTH`, `DISALLOW_UNINSTALL_APPS`...), tắt `cameraDisabled` & `screenCaptureDisabled` | Nâng cao trải nghiệm |
| **Chuyển file hai chiều (File Shuttle)** | `addCrossProfileIntentFilter` hai chiều (`FLAG_MANAGED_CAN_ACCESS_PARENT \| FLAG_PARENT_CAN_ACCESS_MANAGED`) cho `SEND`, `SEND_MULTIPLE`, `GET_CONTENT`, `OPEN_DOCUMENT`, `PICK` + `DocumentsProvider` (SAF) + màn hình chọn nhanh ảnh/video lưu thẳng vào `Downloads/DualWork` hoặc `Pictures/DualWork` | Shelter File Shuttle |
| **Nhân bản & Cài APK cục bộ** | Danh sách app Cá nhân có nút **Nhân bản** (`installExistingPackage` + dự phòng `PackageInstaller` / `ACTION_INSTALL_PACKAGE` / Play Store) và chọn file `.apk` cục bộ (hỗ trợ split APK) để cài riêng vào Công việc | Island / Insular / Shelter |
| **Đóng băng ứng dụng** | Chọn 1 trong 2 chế độ: **Ẩn hoàn toàn** (`setApplicationHidden`) hoặc **Đóng băng tạm** (`setPackagesSuspended`). Hỗ trợ đóng băng từng app, hàng loạt, và **Shortcut tự rã đông** (ghim ra màn hình chính, bấm là mở băng → chạy app, tùy chọn tự đóng băng lại khi tắt màn hình) | Shelter + Island |
| **Tạm dừng nhanh Hồ sơ** | **Quick Settings Tile** (`TileService`), **Home Screen Widget**, hẹn giờ tự tạm dừng (15p / 30p / 1g / 2g / theo giờ hàng ngày) và tự tạm dừng khi tắt màn hình | Insular / Island |
| **Quyền riêng tư & Xóa an toàn** | Công tắc bật/tắt Caller ID & danh bạ chéo, Clipboard 2 chiều, chia sẻ file vào CV, chế độ chặn tự cấp quyền nhạy cảm (`PERMISSION_POLICY_AUTO_DENY`), Health Check tính năng gốc, và xóa Hồ sơ bằng `wipeData(0)` qua xác nhận 2 bước | Đầy đủ |
| **Giao diện hiện đại** | Jetpack Compose Material 3, hỗ trợ **Dark Mode**, **Dynamic Color (Material You)**, 4 tab gọn gàng: `Cá nhân` \| `Công việc` \| `Chuyển file` \| `Cài đặt` | Material 3 |

---

## Yêu cầu hệ thống & Tải APK

- **Android 8.0 (API 26)** trở lên (tối ưu cho Android 12–15, `targetSdk 35`).
- Thiết bị hỗ trợ tính năng `android.software.managed_users` (đa số điện thoại thương mại đều có).
- **Cách tải APK tự động từ GitHub Actions:**
  1. Mở tab **Actions** trên repository GitHub này.
  2. Chọn lần chạy mới nhất của workflow **Build DualWork Debug APK**.
  3. Cuộn xuống mục **Artifacts** và tải file **`DualWork-debug-apk`**.
  4. Giải nén lấy `app-debug.apk` và cài đặt lên điện thoại.
- **Hoặc tự build bằng dòng lệnh:**
  ```bash
  ./gradlew assembleDebug
  # File APK xuất tại: app/build/outputs/apk/debug/app-debug.apk
  ```

---

## Hướng dẫn cấp quyền & tạo Hồ sơ công việc lần đầu

1. Cài đặt và mở **DualWork** (ở Hồ sơ cá nhân).
2. Chuyển sang tab **Công việc**. Ứng dụng sẽ tự kiểm tra khả năng tương thích (`isProvisioningAllowed`).
3. Nhấn nút **Tạo Hồ sơ công việc "Công việc"**.
4. Hệ thống Android sẽ mở trình thiết lập Hồ sơ công việc chính thức:
   - Xác nhận **Chấp nhận & Tiếp tục** (Accept & continue).
   - Chờ hệ thống tách không gian dữ liệu (khoảng 15–45 giây).
5. Khi hoàn tất, DualWork sẽ **tự động**:
   - Đặt tên hồ sơ là **"Công việc"**.
   - Gọi `setProfileEnabled()`.
   - Khởi tạo các bộ lọc chia sẻ hai chiều và mở toàn bộ tính năng gốc.
   - Tạo thêm một biểu tượng **DualWork có dấu cặp công việc** ở danh sách ứng dụng.
6. **Lưu ý quan trọng:** Android chỉ trao quyền quản trị trực tiếp (**Profile Owner**) cho **bản DualWork bên trong Hồ sơ công việc**. Bạn có thể bấm biểu tượng **⇆ (Đổi hồ sơ)** ở góc trên cùng bên phải app để nhảy qua lại nhanh giữa 2 bản Cá nhân và Công việc.

---

## Lưu ý quan trọng cho từng hãng máy (OEM)

### Xiaomi / Redmi / POCO (MIUI / HyperOS)
- Tắt **Không gian thứ hai (Second Space)** trước khi tạo Hồ sơ công việc (Android thường chỉ cho phép 1 không gian tách biệt).
- Trong phần **Ứng dụng kép (Dual Apps)** hệ thống: không xung đột hoàn toàn nhưng một số bản MIUI cũ có thể giới hạn — nếu tạo báo lỗi, hãy tạm tắt Dual Apps trước khi thiết lập.
- Vào **Thông tin ứng dụng → DualWork → Tiết kiệm pin**: chọn **Không hạn chế** và bật **Tự khởi chạy** để Widget, hẹn giờ tạm dừng và tính năng tự đóng băng khi tắt màn hình hoạt động ổn định.

### Samsung (One UI)
- **Thư mục bảo mật (Secure Folder)** trên một số bản One UI không xung đột, nhưng nếu máy đã kích hoạt tài khoản doanh nghiệp/MDM thì `isProvisioningAllowed` sẽ trả về `false`.
- Sinh trắc học (vân tay/khuôn mặt) và camera gốc vẫn dùng bình thường trong Hồ sơ công việc.

### Oppo / Realme / OnePlus (ColorOS / OxygenOS)
- Nếu không tạo được Hồ sơ công việc, hãy kiểm tra mục **System Cloner (Trình nhân bản hệ thống)** hoặc **Nhiều người dùng** và tắt đi trước khi thử lại.
- Tắt tối ưu hóa pin cực đoan cho DualWork để dịch vụ theo dõi tắt màn hình không bị giết sớm.

### Pixel / Android 15 (Private Space)
- Nếu bạn đã tạo **Không gian riêng tư (Private Space)** trên Android 15, một số thiết bị vẫn chỉ cho phép 1 hồ sơ quản lý chính. Kiểm tra thẻ **Kiểm tra tương thích** ở tab Công việc để biết trạng thái chính xác.

---

## Hướng dẫn chuyển & chia sẻ file hai chiều (Cá nhân ↔ Công việc)

DualWork hỗ trợ **3 cách** chuyển ảnh, video, tài liệu qua lại:

1. **File Shuttle ngay trong DualWork (Tab "Chuyển file")**
   - Chọn thư mục đích ở hồ sơ nhận: `Downloads/DualWork` hoặc `Pictures/DualWork`.
   - Bấm **Ảnh / Video** hoặc **Chọn tệp** (không cần cấp quyền bộ nhớ), **HOẶC** cấp quyền đọc ảnh/video để tích chọn nhanh nhiều mục ngay trong ứng dụng.
   - Bấm **Gửi** — DualWork chuyển thẳng sang hồ sơ đối diện qua `IntentForwarderActivity`, sao chép file và hiển thị thông báo kèm nút mở ngay.

2. **Từ nút Chia sẻ (Share Sheet) của mọi ứng dụng**
   - Trong Thư viện, Zalo, Telegram, Chrome, Trình quản lý tệp... bấm **Chia sẻ**.
   - Chọn **DualWork Shuttle (Lưu hồ sơ đối diện)** — tệp sẽ tự động bay sang `Downloads/DualWork` hoặc `Pictures/DualWork` bên hồ sơ kia.

3. **Qua kho file chéo `DocumentsProvider` (SAF)**
   - Trong DualWork (tab Chuyển file) bấm **Mở kho file chéo**, hoặc mở ứng dụng **Tệp (Files)** hệ thống → chọn tab **Cá nhân / Công việc** → chọn **DualWork Shuttle** để duyệt/chép trực tiếp.

4. **Chia sẻ Clipboard**
   - Mặc định được **bật** (không đặt `DISALLOW_CROSS_PROFILE_COPY_PASTE`), giúp sao chép văn bản/OTP qua lại tức thì. Bạn có thể bật/tắt tùy ý ở tab **Cài đặt → Quyền riêng tư hai hồ sơ**.

---

## Nhân bản, Đóng băng, Shortcut tự rã đông & Bật/Tắt nhanh

- **Nhân bản ứng dụng:** Vào tab **Cá nhân** → nhấn **Nhân bản** cạnh ứng dụng muốn tách. DualWork ưu tiên gọi `DevicePolicyManager.installExistingPackage()`; với ứng dụng bên thứ ba bị Android hạn chế, app tự động dự phòng bằng phiên `PackageInstaller` (hỗ trợ cả split APK), `ACTION_INSTALL_PACKAGE`, hoặc mở Play Store bên Công việc.
- **Cài file `.apk` cục bộ:** Nhấn **Cài file .apk vào Công việc** ở tab Cá nhân hoặc Công việc để cài riêng APK mà không ảnh hưởng hồ sơ cá nhân.
- **Đóng băng hàng loạt:** Vào tab **Công việc** → chọn chế độ **Ẩn hoàn toàn** hoặc **Đóng băng tạm** (trong Cài đặt) → nhấn biểu tượng bông tuyết hoặc **Chọn nhiều** để đóng băng hàng loạt.
- **Shortcut tự rã đông:** Nhấn menu `⋮` của ứng dụng trong tab Công việc → **Ghim shortcut tự rã đông**. Khi bấm icon ngoài màn hình chính, app tự mở băng rồi khởi chạy ngay; nếu bật **Tự đóng băng lại khi tắt màn hình**, ứng dụng sẽ tự đóng băng ngay khi bạn khóa máy.
- **Quick Settings Tile & Widget:**
  - Kéo thanh thông báo xuống → nhấn biểu tượng **Chỉnh sửa** → kéo ô **Hồ sơ CV** lên khu vực dùng nhanh.
  - Vào **Cài đặt → Ghim Widget** để thêm nút Bật/Tắt nhanh ra màn hình chính.
  - *Lưu ý kỹ thuật Android:* Trên hầu hết máy chưa đặt DualWork làm launcher mặc định, hệ thống chặn ứng dụng bên thứ ba gọi trực tiếp `requestQuietModeEnabled`. DualWork tự động chuyển sang cơ chế **đóng băng/mở băng hàng loạt toàn bộ ứng dụng người dùng** bằng quyền Profile Owner — đảm bảo tạm dừng thật 100% mà không cần root hay Shizuku!

---

## Hướng dẫn gỡ bỏ / xóa Hồ sơ công việc an toàn

1. **Sao lưu dữ liệu trước:** Dùng tab **Chuyển file** (bên bản Công việc) để gửi mọi ảnh, video, tài liệu quan trọng về Hồ sơ cá nhân.
2. Mở tab **Cài đặt** → cuộn xuống mục **Vùng nguy hiểm**.
3. Nhấn **Xóa Hồ sơ công việc**.
4. Hoàn thành **xác nhận 2 bước** (Bước 1 đọc cảnh báo, Bước 2 nhập chữ **`XOA`**).
5. DualWork gọi `DevicePolicyManager.wipeData(0)` để gỡ bỏ sạch toàn bộ Hồ sơ công việc. **Dữ liệu và ứng dụng ở Hồ sơ cá nhân được giữ nguyên 100%.**

*(Ngoài ra bạn cũng có thể gỡ trong **Cài đặt máy → Mật khẩu & tài khoản / Tài khoản → Công việc → Xóa hồ sơ công việc**.)*

---

## Cấu trúc mã nguồn

```text
├── .github/workflows/build-apk.yml        # GitHub Actions tự build APK debug khi push main
├── app/src/main/
│   ├── AndroidManifest.xml                # Khai báo Receiver, Provisioning API 31+, Tile, Widget, Provider
│   ├── res/                               # Tài nguyên tiếng Việt, vector icon, XML device_admin & widget
│   └── java/com/dualwork/app/
│       ├── admin/                         # DualWorkAdminReceiver, PolicyConfigurator, Provisioning API 31+
│       ├── bridge/                        # CrossProfileActions (IntentForwarderActivity) & CommandActivity
│       ├── cloner/                        # AppCloner, InstallStatusReceiver (PackageInstaller)
│       ├── core/                          # ProfileManager, NotificationHelper
│       ├── data/                          # Models, DualWorkPrefs
│       ├── freezer/                       # AppFreezer, UnfreezeLaunchActivity, ScreenOffMonitorService, ToggleHelper
│       ├── scheduler/                     # AutoPauseWorker, AutoPauseScheduler, BootReceiver
│       ├── shuttle/                       # FileShuttleManager, DualWorkDocumentsProvider, ReceiverActivity
│       ├── tile/                          # WorkProfileTileService (Quick Settings)
│       ├── widget/                        # WorkProfileWidgetProvider (AppWidget)
│       └── ui/                            # Material 3 Theme, ViewModel & 4 tab screens
└── app/src/test/                          # JVM unit tests
```
