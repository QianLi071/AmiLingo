import unittest

import career_job_import_xlsx as imp


class ImportHelpersTest(unittest.TestCase):
    def test_parse_deadline_handles_sheet_formats(self):
        self.assertEqual("2026-12-31", imp.parse_deadline("2026-12-31"))
        self.assertEqual("2026-06-30", imp.parse_deadline("2026/6/30"))
        self.assertIsNone(imp.parse_deadline("尽快投递"))
        self.assertTrue(imp.is_expired("2026-10-01"))
        self.assertFalse(imp.is_expired("2026-12-06"))
        self.assertFalse(imp.is_expired(None))

    def test_classify_mainland_batches(self):
        summer = imp.classify_mainland("实习, 暑期实习", "算法实习生", "X")
        self.assertEqual(("INTERNSHIP", "SUMMER"), (summer["jobType"], summer["internshipKind"]))
        winter = imp.classify_mainland("实习, 寒假实习", "运营", "X")
        self.assertEqual("WINTER", winter["internshipKind"])
        regular = imp.classify_mainland("实习", "运营", "X")
        self.assertEqual("REGULAR", regular["internshipKind"])
        early = imp.classify_mainland("秋招提前批", "工程师", "X")
        self.assertEqual(("FULL_TIME", "Early autumn batch"), (early["jobType"], early["recruitBatch"]))
        trainee = imp.classify_mainland("秋招专场", "管理培训生", "X")
        self.assertEqual("GRADUATE_PROGRAM", trainee["jobType"])
        self.assertIsNone(trainee["internshipKind"])
        self.assertEqual("Autumn supplementary round", imp.classify_mainland("秋招补录", "工程师", "X")["recruitBatch"])

    def test_text_helpers_never_leave_chinese_punctuation(self):
        self.assertEqual("Class of 2027, 2028", imp.graduating_classes("2027届, 2028届"))
        self.assertEqual("any graduating class", imp.graduating_classes("不限届"))
        self.assertEqual("Bachelor's, Master's", imp.education_text("本科、硕士"))
        self.assertEqual("Roles (A); B", imp.ascii_punct("Roles（A）；B"))
        self.assertTrue(imp.has_cjk("实习"))
        self.assertFalse(imp.has_cjk("Intern"))

    def test_note_watermark_and_title_composition(self):
        self.assertEqual("", imp.usable_note("/"))
        self.assertEqual("", imp.usable_note("小红书-婉清学姐冲冲冲的店唯一正版"))
        self.assertEqual("Bring a portfolio", imp.usable_note("Bring a portfolio"))
        roles = ["Intern (Artificial Intelligence)", "Intern (Computer Science)", "Software Engineering Intern", "Data Intern"]
        title = imp.compose_title(roles, limit=70)
        self.assertTrue(title.endswith(" and more"))
        self.assertLessEqual(len(title), 70)
        self.assertNotIn("…", title)
        self.assertEqual("A, B", imp.compose_title(["A", "B"]))

    def test_translate_all_drops_batches_that_still_contain_chinese(self):
        import tempfile
        from pathlib import Path
        rows = [
            {"id": "a", "tr": {"company": "零跑汽车", "roles": "硬件工程师"}},
            {"id": "b", "tr": {"company": "百度", "roles": "算法实习生"}},
        ]

        def fake(items, _key):
            out = {}
            for item in items:
                good = item["id"] == "a"
                out[item["id"]] = {"company": "Leapmotor" if good else "百度", "roles": "Hardware Engineer" if good else "Algorithm Intern"}
            return out

        with tempfile.TemporaryDirectory() as tmp:
            warnings = imp.translate_all(rows, "k", Path(tmp) / "c.json", workers=1, batch=2, translator=fake)
        self.assertEqual("Leapmotor", rows[0]["en"]["company"])
        self.assertNotIn("en", rows[1])
        self.assertEqual(1, len(warnings))

    def test_builders_produce_english_only_with_original_kept(self):
        row = {
            "id": "cn-1", "url": "https://example.com/apply", "deadline": None, "updated": "2026-12-04",
            "jobType": "INTERNSHIP", "internshipKind": "SUMMER", "recruitBatch": "Summer internship",
            "companyType": "外企", "classes": "2027届", "education": "本科、硕士", "writtenTest": "有笔试",
            "tr": {"company": "某公司", "industry": "金融", "roles": "分析师 | 研究员", "location": "上海", "major": "", "note": ""},
            "en": {"company": "Example Co", "industry": "Finance", "roles": "Analyst | Researcher", "location": "Shanghai",
                   "major": "", "note": ""},
        }
        posting = imp.finalize([row], imp.build_mainland)[0]
        self.assertEqual("SUMMER", posting["internshipKind"])
        self.assertEqual("Analyst, Researcher", posting["positionTitle"])
        self.assertIn("Written test required", posting["requirements"])
        self.assertIn("Class of 2027", posting["requirements"])
        self.assertEqual("某公司", posting["originalFields"]["company"])
        for key, value in posting.items():
            if key != "originalFields" and isinstance(value, str):
                self.assertFalse(imp.has_cjk(value), key)

    def test_select_mainland_keeps_graduate_programmes_and_limits_company_rows(self):
        def make(i, company, label, job_type="INTERNSHIP"):
            return {"id": f"r{i}", "url": f"https://x/{i}", "updated": f"2026-12-{(i % 28) + 1:02d}",
                    "recruitBatch": label, "jobType": job_type, "companyType": "民企", "deadline": None,
                    "tr": {"company": company}}
        rows = [make(i, "SameCo", "Summer internship") for i in range(10)]
        rows += [make(100 + i, f"Co{i}", "Summer internship") for i in range(30)]
        rows += [make(200, "Trainee Co", "Autumn campus recruitment", "GRADUATE_PROGRAM")]
        chosen = imp.select_mainland(rows, 100)
        self.assertIn("r200", {r["id"] for r in chosen})
        self.assertLessEqual(sum(1 for r in chosen if r["tr"]["company"] == "SameCo"), 2)


if __name__ == "__main__":
    unittest.main()
