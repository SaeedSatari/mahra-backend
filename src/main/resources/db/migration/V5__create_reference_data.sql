-- Reference data for the carpet catalog. Persian (fa) is the primary language. Change via new migrations only.

CREATE TABLE ref_region (
    code       VARCHAR(40)  PRIMARY KEY,
    name_fa    VARCHAR(120) NOT NULL,
    name_en    VARCHAR(120) NOT NULL,
    sort_order INT          NOT NULL DEFAULT 0,
    active     BOOLEAN      NOT NULL DEFAULT TRUE
);

INSERT INTO ref_region (code, name_fa, name_en, sort_order) VALUES
    ('TABRIZ', 'تبریز', 'Tabriz', 0),
    ('ISFAHAN', 'اصفهان', 'Isfahan', 10),
    ('KASHAN', 'کاشان', 'Kashan', 20),
    ('QOM', 'قم', 'Qom', 30),
    ('NAIN', 'نایین', 'Nain', 40),
    ('KERMAN', 'کرمان', 'Kerman', 50),
    ('MASHHAD', 'مشهد', 'Mashhad', 60),
    ('BIJAR', 'بیجار', 'Bijar', 70),
    ('HERIZ', 'هریس', 'Heriz', 80),
    ('SARAB', 'سراب', 'Sarab', 90),
    ('SANANDAJ', 'سنندج', 'Sanandaj (Senneh)', 100),
    ('HAMEDAN', 'همدان', 'Hamedan', 110),
    ('MALAYER', 'ملایر', 'Malayer', 120),
    ('SHIRAZ', 'شیراز', 'Shiraz', 130),
    ('QASHQAI', 'قشقایی', 'Qashqai', 140),
    ('BAKHTIARI', 'بختیاری', 'Bakhtiari', 150),
    ('TURKMEN', 'ترکمن', 'Turkmen', 160),
    ('BALUCH', 'بلوچ', 'Baluch', 170),
    ('AFSHAR', 'افشار', 'Afshar', 180),
    ('YAZD', 'یزد', 'Yazd', 190),
    ('ARAK', 'اراک', 'Arak (Sultanabad)', 200),
    ('VARAMIN', 'ورامین', 'Varamin', 210),
    ('SAVEH', 'ساوه', 'Saveh', 220),
    ('ARDABIL', 'اردبیل', 'Ardabil', 230),
    ('OTHER', 'سایر', 'Other', 240);

CREATE TABLE ref_design (
    code       VARCHAR(40)  PRIMARY KEY,
    name_fa    VARCHAR(120) NOT NULL,
    name_en    VARCHAR(120) NOT NULL,
    sort_order INT          NOT NULL DEFAULT 0,
    active     BOOLEAN      NOT NULL DEFAULT TRUE
);

INSERT INTO ref_design (code, name_fa, name_en, sort_order) VALUES
    ('HERATI', 'هراتی', 'Herati', 0),
    ('MAHI', 'ماهی', 'Mahi (fish)', 10),
    ('BOTEH', 'بته‌ای', 'Boteh', 20),
    ('LACHAK_TORANJ', 'لچک ترنج', 'Lachak-Toranj', 30),
    ('SHAH_ABBASI', 'شاه‌عباسی', 'Shah Abbasi', 40),
    ('MEDALLION', 'ترنجی', 'Medallion', 50),
    ('GARDEN', 'باغی', 'Garden', 60),
    ('TREE_OF_LIFE', 'درخت زندگی', 'Tree of life', 70),
    ('HUNTING', 'شکارگاه', 'Hunting scene', 80),
    ('GOL_FARANG', 'گل‌فرنگ', 'Gol Farang', 90),
    ('AFSHAN', 'افشان', 'Afshan', 100),
    ('KHESHTI', 'خشتی', 'Kheshti', 110),
    ('GEOMETRIC', 'هندسی', 'Geometric', 120),
    ('PICTORIAL', 'تصویری', 'Pictorial', 130),
    ('OTHER', 'سایر', 'Other', 140);

CREATE TABLE ref_material (
    code       VARCHAR(40)  PRIMARY KEY,
    name_fa    VARCHAR(120) NOT NULL,
    name_en    VARCHAR(120) NOT NULL,
    sort_order INT          NOT NULL DEFAULT 0,
    active     BOOLEAN      NOT NULL DEFAULT TRUE
);

INSERT INTO ref_material (code, name_fa, name_en, sort_order) VALUES
    ('WOOL', 'پشم', 'Wool', 0),
    ('KORK_WOOL', 'پشم کرک', 'Kork wool', 10),
    ('SILK', 'ابریشم', 'Silk', 20),
    ('COTTON', 'پنبه', 'Cotton', 30),
    ('GOAT_HAIR', 'موی بز', 'Goat hair', 40),
    ('CAMEL_HAIR', 'موی شتر', 'Camel hair', 50),
    ('OTHER', 'سایر', 'Other', 60);

CREATE TABLE ref_color (
    code       VARCHAR(40)  PRIMARY KEY,
    name_fa    VARCHAR(120) NOT NULL,
    name_en    VARCHAR(120) NOT NULL,
    sort_order INT          NOT NULL DEFAULT 0,
    active     BOOLEAN      NOT NULL DEFAULT TRUE
);

INSERT INTO ref_color (code, name_fa, name_en, sort_order) VALUES
    ('RED', 'قرمز', 'Red', 0),
    ('BURGUNDY', 'لاکی', 'Burgundy', 10),
    ('NAVY', 'سرمه‌ای', 'Navy', 20),
    ('BLUE', 'آبی', 'Blue', 30),
    ('TURQUOISE', 'فیروزه‌ای', 'Turquoise', 40),
    ('GREEN', 'سبز', 'Green', 50),
    ('IVORY', 'کرم', 'Ivory', 60),
    ('BEIGE', 'بژ', 'Beige', 70),
    ('BROWN', 'قهوه‌ای', 'Brown', 80),
    ('GOLD', 'طلایی', 'Gold', 90),
    ('ORANGE', 'نارنجی', 'Orange', 100),
    ('PINK', 'صورتی', 'Pink', 110),
    ('GREY', 'طوسی', 'Grey', 120),
    ('BLACK', 'مشکی', 'Black', 130);

CREATE TABLE ref_carpet_type (
    code       VARCHAR(40)  PRIMARY KEY,
    name_fa    VARCHAR(120) NOT NULL,
    name_en    VARCHAR(120) NOT NULL,
    sort_order INT          NOT NULL DEFAULT 0,
    active     BOOLEAN      NOT NULL DEFAULT TRUE
);

INSERT INTO ref_carpet_type (code, name_fa, name_en, sort_order) VALUES
    ('NEW_HANDMADE', 'دست‌باف نو', 'New handmade carpet', 0),
    ('VINTAGE', 'نیمه‌عتیقه', 'Vintage carpet', 10),
    ('ANTIQUE', 'عتیقه', 'Antique carpet', 20),
    ('COLLECTIBLE', 'کلکسیونی', 'Collectible carpet', 30),
    ('ANTIQUE_RUG_RUNNER', 'قالیچه و کناره عتیقه', 'Antique rug or runner', 40),
    ('KILIM_TEXTILE', 'گلیم و منسوجات دست‌باف', 'Kilim and handmade textile', 50),
    ('CUSTOM_MADE', 'سفارشی', 'Custom-made carpet', 60);

CREATE TABLE ref_condition (
    code       VARCHAR(40)  PRIMARY KEY,
    name_fa    VARCHAR(120) NOT NULL,
    name_en    VARCHAR(120) NOT NULL,
    sort_order INT          NOT NULL DEFAULT 0,
    active     BOOLEAN      NOT NULL DEFAULT TRUE
);

INSERT INTO ref_condition (code, name_fa, name_en, sort_order) VALUES
    ('MINT', 'بی‌نقص', 'Mint', 0),
    ('EXCELLENT', 'عالی', 'Excellent', 10),
    ('GOOD', 'خوب', 'Good', 20),
    ('FAIR', 'متوسط', 'Fair', 30),
    ('WORN', 'فرسوده', 'Worn', 40),
    ('NEEDS_RESTORATION', 'نیازمند مرمت', 'Needs restoration', 50);

CREATE TABLE ref_knot_type (
    code       VARCHAR(40)  PRIMARY KEY,
    name_fa    VARCHAR(120) NOT NULL,
    name_en    VARCHAR(120) NOT NULL,
    sort_order INT          NOT NULL DEFAULT 0,
    active     BOOLEAN      NOT NULL DEFAULT TRUE
);

INSERT INTO ref_knot_type (code, name_fa, name_en, sort_order) VALUES
    ('PERSIAN_ASYMMETRIC', 'گره فارسی (نامتقارن)', 'Persian (asymmetric)', 0),
    ('TURKISH_SYMMETRIC', 'گره ترکی (متقارن)', 'Turkish (symmetric)', 10),
    ('JUFTI', 'گره جفتی', 'Jufti', 20);
