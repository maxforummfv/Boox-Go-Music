# Boox Go Music

*A Music Player by Dương Bùi*

Boox Go Music là ứng dụng nghe nhạc offline dành cho Android, được phát triển với ưu tiên dành cho máy đọc sách BOOX và các thiết bị màn hình E-Ink. Mục tiêu của dự án là tạo ra một trình phát nhạc gọn gàng, dễ sử dụng, hạn chế làm mới màn hình không cần thiết và không phụ thuộc vào kết nối mạng.

Đây là dự án cá nhân của Dương Bùi, không phải ứng dụng chính thức của BOOX. Mọi góp ý từ cộng đồng đều được hoan nghênh.

[**Tải APK**](https://github.com/maxforummfv/Boox-Go-Music/releases) · [Góp ý và báo lỗi](https://github.com/maxforummfv/Boox-Go-Music/issues)

> **Phiên bản hiện tại: v0.1.3-alpha.** Ứng dụng vẫn đang trong giai đoạn thử nghiệm. Các phiên bản trước đã được tác giả trải nghiệm trên BOOX Go 7; những thay đổi mới và khả năng tương thích với các thiết bị khác cần được kiểm thử thêm.

## Phong cách thiết kế

Giao diện trắng đen, lấy cảm hứng từ tranh khắc mực và kiểu chữ sách, ưu tiên sự thoáng đãng, dễ đọc trên màn hình E-Ink. Hình bên dưới là bản phác thảo ý tưởng ban đầu, không phải ảnh chụp giao diện của phiên bản hiện tại.

<img src="app/src/main/assets/header_reference.png" alt="Ý tưởng thiết kế ban đầu của Boox Go Music" width="480" />

## Tính năng chính

- Phát nhạc MP3, M4A và các định dạng được Android hỗ trợ từ bộ nhớ thiết bị.
- Quản lý nhiều thư mục nhạc, bao gồm thư mục con. Tự chuyển đến Thư viện sau khi quét thành công.
- Phát nhạc trong nền, điều khiển từ hệ thống và tai nghe tương thích.
- Tạo danh sách phát, tìm kiếm, chỉnh sửa thông tin bài hát và đánh dấu yêu thích bằng một chạm.
- Hiển thị ảnh bìa có sẵn trong bài nhạc; dùng hình đĩa vinyl nét khắc sáng khi không có ảnh.
- Giao diện trắng đen với font Bokerlam, tùy chỉnh cỡ chữ và ảnh nền.
- Hiệu ứng phát nhạc nhẹ tùy chọn, cập nhật tiến trình khoảng một lần mỗi giây khi trình phát đang hiển thị và phát nhạc.
- Tinh chỉnh âm thanh cơ bản với Bass, Vocal, Treble và các chế độ Flat, Pop, Rock, Acoustic, Vocal; có Equalizer chuyên sâu, tự chừa khoảng giảm nguy cơ vỡ tiếng, điều chỉnh âm lượng và hẹn giờ ngủ. Khả năng hỗ trợ phụ thuộc thiết bị.
- Bố cục tự thích ứng với màn hình dọc và ngang; từ v0.1.3, điện thoại có màn hình dọc dài sử dụng bố cục trình phát thu gọn, dành thêm diện tích cho danh sách nhạc.
- Có sẵn bài nhạc mẫu *Chronicle of Signers* để thử ngay sau khi cài đặt.
- Không quảng cáo, không yêu cầu quyền INTERNET.

## Hướng dẫn cài đặt

1. Truy cập mục [Releases](https://github.com/maxforummfv/Boox-Go-Music/releases) và chọn phiên bản đã phát hành.
2. Tải file APK trong mục Assets rồi mở trên thiết bị Android. Cho phép cài đặt từ nguồn tải nếu hệ thống yêu cầu.
3. Mở Boox Go Music, thử bài nhạc mẫu hoặc vào **Cài đặt → Thư mục nhạc** để thêm nhạc của mình.
4. Các bản cập nhật được ký bằng cùng chứng chỉ có thể cài đè lên bản cũ.

## Đóng góp và báo lỗi

Nếu gặp vấn đề hoặc có ý tưởng cải thiện ứng dụng, hãy gửi góp ý tại [Issues](https://github.com/maxforummfv/Boox-Go-Music/issues). Khi báo lỗi, vui lòng ghi rõ tên thiết bị, phiên bản Android, chế độ hiển thị và các bước tái hiện lỗi. Tránh đính kèm tệp nhạc cá nhân, thông tin tài khoản hoặc ảnh chụp chứa dữ liệu riêng tư.

Đặc biệt mong nhận được phản hồi về tốc độ làm mới màn hình E-Ink, bố cục trên thiết bị khác nhau, khả năng phát nhạc nền và thời lượng pin. Hiệu quả thực tế có thể khác nhau tùy thiết bị, firmware và cài đặt.

## Biên dịch từ mã nguồn

- Yêu cầu: Android Studio, JDK 17 và Android SDK Platform 35.
- Mở repository dưới dạng dự án Gradle và đồng bộ các thư viện.
- Biên dịch bản debug và chạy kiểm thử:
  - Windows: `gradlew.bat :app:assembleDebug :app:testDebugUnitTest`
  - macOS/Linux: `./gradlew :app:assembleDebug :app:testDebugUnitTest`
- Bản debug sử dụng chứng chỉ phát triển Android cục bộ, không thể cài đè lên APK phát hành nếu khác chữ ký. Hãy dùng thiết bị thử nghiệm riêng hoặc sao lưu dữ liệu trước khi gỡ ứng dụng khác chữ ký.
- Khóa ký bản phát hành chính thức không được lưu trên Git. Xem [BUILDING.md](BUILDING.md) để biết cách cấu hình ký APK bằng biến môi trường.
- APK phát hành được cung cấp riêng trong mục Releases, không lưu trực tiếp trong mã nguồn.

## Tình trạng dự án và giấy phép

Mã nguồn được công khai để cộng đồng tham khảo, kiểm tra và góp ý. Hiện dự án chưa lựa chọn giấy phép chung cho mã nguồn. Các thành phần của bên thứ ba giữ nguyên giấy phép tương ứng; tài nguyên đính kèm được đưa vào theo xác nhận quyền phân phối của tác giả, không đồng nghĩa với việc chuyển giao quyền sở hữu hoặc cấp lại giấy phép.
