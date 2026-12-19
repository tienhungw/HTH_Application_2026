-- running_db và route_db cần dữ liệu không gian (lộ trình, điểm GPS)

\connect running_db
CREATE EXTENSION IF NOT EXISTS postgis;

\connect route_db
CREATE EXTENSION IF NOT EXISTS postgis;

-- Image postgis/postgis không có sẵn pgrouting: bắt lỗi để không làm hỏng quá trình khởi tạo
DO $$
BEGIN
  CREATE EXTENSION IF NOT EXISTS pgrouting;
EXCEPTION WHEN OTHERS THEN
  RAISE NOTICE 'pgrouting is not available in this image, skipping (%)', SQLERRM;
END
$$;
