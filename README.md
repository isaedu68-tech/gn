# Quay Màn Hình – app Android quay màn hình có âm thanh

**Tính năng**
- Quay màn hình MP4 (H.264, 30 fps, tối đa ~1080p)
- Âm thanh: **trong máy** (game, YouTube…), **micro**, **cả hai trộn lại**, hoặc không tiếng
- Dừng quay ngay từ thanh thông báo
- Video tự lưu vào thư viện: `Movies/ScreenRecorder`
- Chạy trên Android 10 trở lên, không dùng thư viện ngoài

## Cách build APK (không cần máy tính) – dùng GitHub
1. Tạo tài khoản và một repository mới trên github.com.
2. Giải nén file zip, rồi tải **toàn bộ** thư mục lên repo (bấm *Add file → Upload files*).
   Nhớ tải lên cả thư mục ẩn `.github` (nếu trình duyệt trên điện thoại không cho tải thư mục ẩn,
   hãy tạo file `.github/workflows/build-apk.yml` bằng *Add file → Create new file* rồi dán nội dung vào).
3. Vào tab **Actions**: GitHub tự build trong khoảng 3–5 phút.
4. Mở lần chạy vừa xong, kéo xuống mục **Artifacts**, tải `QuayManHinh-apk`, giải nén ra file `.apk`.
5. Mở file APK trên điện thoại và cho phép "Cài đặt ứng dụng không rõ nguồn gốc".

## Cách build bằng Android Studio
Mở thư mục này bằng Android Studio → *Build → Build APK(s)*.
Hoặc dùng lệnh: `./gradlew assembleRelease` → file ở `app/build/outputs/apk/release/`.

## Lưu ý
- Âm thanh trong máy: một số app chặn thu âm thanh (ví dụ Netflix, một số app gọi điện), khi đó phần tiếng của app đó sẽ bị im.
- Tiếng cuộc gọi điện thoại không thu được (Android chặn).
