const { withAppBuildGradle } = require('expo/config-plugins');

/**
 * Ép Gradle dùng CMake mới (kèm ninja >= 1.12) khi build native trên Windows.
 * CMake mặc định 3.22.1 đi kèm ninja 1.10 không hỗ trợ đường dẫn > 260 ký tự, nên codegen của
 * react-native-gesture-handler 3.x báo "Filename longer than 260 characters". Ghi bằng plugin để
 * `expo prebuild` không xóa mất (thư mục android/ được sinh lại mỗi lần).
 * Cần cài sẵn phiên bản này trong Android SDK (SDK Manager → SDK Tools → CMake).
 */
const MARKER = '// @generated withCmakeVersion';

module.exports = function withCmakeVersion(config, version = '3.31.6') {
  return withAppBuildGradle(config, (cfg) => {
    if (!cfg.modResults.contents.includes(MARKER)) {
      cfg.modResults.contents += `
${MARKER}
android {
    externalNativeBuild {
        cmake {
            version "${version}"
        }
    }
}
`;
    }
    return cfg;
  });
};
