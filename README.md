# Ảnh Sạch (Android 11 trở lên)

Xóa dữ liệu ẩn trong ảnh sau khi chỉnh sửa hoặc tạo bằng AI, và dọn ảnh thừa. Chạy hoàn toàn trên máy, không có quyền Internet.

## Tạo APK

**Android Studio:** File → Open → chọn thư mục này → đợi Sync → Build → Build APK(s).

**GitHub, không cần cài gì:** tạo kho mới, tải toàn bộ thư mục lên (kể cả thư mục ẩn `.github`), mở thẻ Actions → Build APK → tải `AnhSach-apk`, giải nén lấy `app-debug.apk`.
Mỗi lần tạo trên GitHub, APK có chữ ký thử nghiệm khác nhau, nên cần gỡ bản cũ trước khi cài bản mới.

## Xử lý từng định dạng

- JPEG, PNG, WebP: chỉ bỏ dữ liệu ẩn, điểm ảnh giữ nguyên.
- HEIC, AVIF và định dạng khác: tạo lại thành JPEG chất lượng 95 (PNG nếu ảnh có nền trong suốt).
- GIF: chưa hỗ trợ.
- Ảnh động (Motion Photo) mất đoạn video; ảnh Ultra HDR mất lớp HDR.
- Giữ lại hồ sơ màu và hướng xoay để ảnh hiển thị đúng.

## Giới hạn

- Không xóa watermark nhìn thấy hoặc watermark chìm trong điểm ảnh (ví dụ SynthID). Ảnh AI vẫn có thể bị nhận ra là ảnh AI.
- Không xóa được bộ nhớ đệm của app khác; Android chỉ cho người dùng tự xóa trong Cài đặt.
- Không xóa được bản đã tải lên máy chủ của app chỉnh ảnh hoặc dịch vụ AI.
