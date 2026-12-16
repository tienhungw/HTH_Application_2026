-- Danh mục bệnh lý ảnh hưởng tới việc chạy bộ.
-- "Không có bệnh" không phải một dòng ở đây mà là health_profiles.has_medical_condition = false;
-- "Bệnh khác" ghi vào health_profiles.other_condition_note.
INSERT INTO medical_conditions (code, name_vi, name_en, display_order) VALUES
    ('HEART',        'Bệnh tim mạch',      'Heart disease',         1),
    ('HYPERTENSION', 'Tăng huyết áp',      'Hypertension',          2),
    ('VESTIBULAR',   'Rối loạn tiền đình', 'Vestibular disorder',   3),
    ('ASTHMA',       'Hen suyễn',          'Asthma',                4),
    ('DIABETES',     'Tiểu đường',         'Diabetes',              5),
    ('JOINT',        'Bệnh xương khớp',    'Joint or bone disease', 6),
    ('EPILEPSY',     'Động kinh',          'Epilepsy',              7);
