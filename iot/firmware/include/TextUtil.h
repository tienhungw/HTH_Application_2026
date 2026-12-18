#pragma once

// Tiện ích chuỗi cho lệnh Serial và trang cấu hình. Thuần C++11, test bằng `pio test -e native`.

#include <stddef.h>
#include <stdint.h>
#include <string.h>

// Gom ký tự Serial thành từng dòng mà không chặn: mỗi lần loop() chỉ đẩy vào số ký tự đang có.
// Dòng dài quá N-1 ký tự bị bỏ cả dòng (không cắt ngang rồi chạy nhầm lệnh).
template <size_t N>
class LineReader {
 public:
  enum Result : uint8_t { None, Line, Overflow };

  // Trả Line khi gặp '\n' hoặc '\r' kết thúc một dòng không rỗng; lấy dòng bằng line()
  Result push(char c) {
    if (c == '\r' || c == '\n') {
      if (overflow_) {
        overflow_ = false;
        length_ = 0;
        return Overflow;
      }
      if (length_ == 0) return None;
      buffer_[length_] = '\0';
      length_ = 0;
      return Line;
    }
    if (overflow_) return None;
    if (length_ >= N - 1) {
      overflow_ = true;
      return None;
    }
    buffer_[length_++] = c;
    return None;
  }

  char *line() { return buffer_; }

 private:
  char buffer_[N] = {};
  size_t length_ = 0;
  bool overflow_ = false;
};

// Tách dòng lệnh thành các tham số, sửa tại chỗ. Ngoặc kép gom cụm có khoảng trắng:
//   config set wifi "Phone cua Nam" "mat khau 123"
// Trả số tham số; -1 nếu thiếu ngoặc kép đóng hoặc quá max tham số.
inline int splitArgs(char *line, char *argv[], int max) {
  int argc = 0;
  char *p = line;
  while (*p) {
    while (*p == ' ' || *p == '\t') ++p;
    if (!*p) break;
    if (argc >= max) return -1;
    if (*p == '"') {
      ++p;
      argv[argc++] = p;
      while (*p && *p != '"') ++p;
      if (*p != '"') return -1;
      *p++ = '\0';
      if (*p && *p != ' ' && *p != '\t') return -1;
    } else {
      argv[argc++] = p;
      while (*p && *p != ' ' && *p != '\t') ++p;
      if (*p) *p++ = '\0';
    }
  }
  return argc;
}

// Ghi chuỗi JSON có ngoặc kép và thoát ký tự đặc biệt (SSID do người khác đặt, không tin được).
// Trả số byte đã ghi (không tính '\0'); bị cắt thì trả 0 và buffer rỗng.
inline size_t writeJsonString(char *out, size_t size, const char *text) {
  static const char hex[] = "0123456789abcdef";
  size_t n = 0;
  if (!out || size < 3) return 0;
  out[n++] = '"';
  for (const unsigned char *p = reinterpret_cast<const unsigned char *>(text ? text : ""); *p; ++p) {
    char escaped[7] = {};
    size_t length = 0;
    if (*p == '"' || *p == '\\') {
      escaped[0] = '\\';
      escaped[1] = static_cast<char>(*p);
      length = 2;
    } else if (*p < 0x20 || *p == '<' || *p == '>' || *p == '&') {
      // < > & cũng thoát để chuỗi chèn vào trang HTML không thành thẻ
      escaped[0] = '\\';
      escaped[1] = 'u';
      escaped[2] = '0';
      escaped[3] = '0';
      escaped[4] = hex[*p >> 4];
      escaped[5] = hex[*p & 0x0F];
      length = 6;
    } else {
      escaped[0] = static_cast<char>(*p);
      length = 1;
    }
    if (n + length + 2 > size) {
      out[0] = '\0';
      return 0;
    }
    memcpy(out + n, escaped, length);
    n += length;
  }
  out[n++] = '"';
  out[n] = '\0';
  return n;
}

// So sánh thời gian không đổi theo vị trí ký tự sai, tránh đoán PIN theo thời gian phản hồi
inline bool constantTimeEquals(const char *a, const char *b) {
  if (!a || !b) return false;
  const size_t la = strlen(a);
  const size_t lb = strlen(b);
  unsigned char diff = static_cast<unsigned char>(la != lb);
  const size_t n = la > lb ? la : lb;
  for (size_t i = 0; i < n; ++i) {
    const unsigned char ca = i < la ? static_cast<unsigned char>(a[i]) : 0;
    const unsigned char cb = i < lb ? static_cast<unsigned char>(b[i]) : 0;
    diff |= static_cast<unsigned char>(ca ^ cb);
  }
  return diff == 0;
}
