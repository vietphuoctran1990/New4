# Ghép Hình E-ink — Sliding Puzzle (kiểu game huyền thoại 9x)

Trò **ghép hình trượt** (sliding puzzle / 15-puzzle) cổ điển — đúng kiểu trò
trong ảnh Sonic ngày xưa: trượt các ô vào ô trống để xếp lại đúng thứ tự.
Ứng dụng được thiết kế **tối ưu cho màn hình e-ink**, dành cho máy đọc sách
**Boyue Likebook Mars** (màn 7.8 inch) chạy **Android 9.0**.

## Tối ưu cho e-ink

- Giao diện **chỉ đen/trắng**, viền dày, độ tương phản cao — không gradient, không đổ bóng.
- **Không có hoạt ảnh trượt**: mỗi nước đi vẽ lại đúng một lần để tránh bóng mờ (ghosting).
- **Chạm để đi** (tap) thay vì kéo, giảm số lần làm tươi màn hình.
- Tắt tăng tốc phần cứng (`hardwareAccelerated=false`) cho hình sắc nét.
- Nút **"Làm mới màn"** chớp đen→trắng để xoá bóng mờ khi cần.

## Tính năng

- Cỡ bàn **3×3 / 4×4 / 5×5** (đổi bằng nút **Cỡ**). Mặc định 4×4 như trò Sonic.
- Hai kiểu chơi (nút **Kiểu**):
  - **Số**: các ô đánh số 1..N.
  - **Ảnh**: cắt một bức ảnh thành các mảnh. Có sẵn ảnh mặc định; có thể **Chọn ảnh**
    từ thư viện máy (kể cả ảnh Sonic của bạn).
- Đếm **số bước** và **thời gian**, thông báo khi hoàn thành.
- Xáo trộn luôn **giải được** (sinh bằng các nước đi hợp lệ ngẫu nhiên).

## Cấu hình build

| Thông số | Giá trị |
|---|---|
| `minSdk` | 21 |
| `targetSdk` | 28 (Android 9.0) |
| `compileSdk` | 34 |
| Ngôn ngữ | Java (không phụ thuộc AndroidX) |
| Android Gradle Plugin | 8.1.4 |
| Gradle | 8.7 |

## Cách build APK

Cần **Android SDK** (cài qua Android Studio hoặc command-line tools).

```bash
# Trỏ tới Android SDK của bạn
echo "sdk.dir=/duong/dan/toi/Android/Sdk" > local.properties

# Build bản debug
./gradlew assembleDebug

# APK nằm tại:
#   app/build/outputs/apk/debug/app-debug.apk
```

Hoặc mở thẳng thư mục này bằng **Android Studio** rồi bấm Run.

## Cài lên Likebook Mars

```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

Hoặc chép file `app-debug.apk` vào máy và mở bằng trình quản lý file để cài
(nhớ bật "Cài đặt từ nguồn không xác định").

## Cách chơi

Chạm vào ô **nằm cạnh ô trống** để trượt nó vào chỗ trống. Xếp lại toàn bộ
ô theo đúng thứ tự (hoặc khôi phục bức ảnh) là thắng.

---

> Lưu ý bản quyền: ảnh Sonic là tài sản của SEGA. Ứng dụng đi kèm một ảnh mặc
> định tự vẽ; bạn có thể tự chọn ảnh bất kỳ từ máy để chơi.
