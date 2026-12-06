-- Reference schema for the 13 career_offer_* tables.
-- JPA remains authoritative and creates/updates the actual schema.
-- IDs are Snowflake BIGINT values; JSON payloads use MEDIUMTEXT for MySQL compatibility.

CREATE TABLE career_offer_offers (
  id BIGINT PRIMARY KEY, workspace_id VARCHAR(64) NOT NULL, company VARCHAR(128) NOT NULL,
  title VARCHAR(128) NOT NULL, industry VARCHAR(64), region VARCHAR(32) NOT NULL, city VARCHAR(64),
  currency CHAR(3) NOT NULL, contract_type VARCHAR(16), source_type VARCHAR(16), source_ref VARCHAR(200),
  verification_status VARCHAR(16), ai_confidence DOUBLE, probation_months INT, probation_pay_rate DOUBLE,
  notice_months INT, non_compete_months INT, non_compete_paid BOOLEAN, termination_notes VARCHAR(2000),
  notes VARCHAR(3000), ratings_json MEDIUMTEXT, missing_json MEDIUMTEXT,
  created_at DATETIME NOT NULL, updated_at DATETIME NOT NULL, INDEX idx_offer_ws (workspace_id)
);

CREATE TABLE career_offer_pay_items (
  id BIGINT PRIMARY KEY, offer_id BIGINT NOT NULL, sort_order INT, item_kind VARCHAR(32) NOT NULL,
  label VARCHAR(120), item_unit VARCHAR(16) NOT NULL, guaranteed_amount DOUBLE, target_amount DOUBLE,
  max_amount DOUBLE, months_per_year DOUBLE, is_guaranteed BOOLEAN, is_recurring BOOLEAN,
  is_taxable BOOLEAN, is_cash BOOLEAN, vesting_years INT, status VARCHAR(16), evidence VARCHAR(1000),
  created_at DATETIME NOT NULL, updated_at DATETIME NOT NULL, INDEX idx_pay_offer (offer_id)
);

CREATE TABLE career_offer_benefits (
  id BIGINT PRIMARY KEY, offer_id BIGINT NOT NULL, sort_order INT, benefit_type VARCHAR(32) NOT NULL,
  label VARCHAR(120), annual_value DOUBLE, status VARCHAR(16), evidence VARCHAR(1000),
  created_at DATETIME NOT NULL, updated_at DATETIME NOT NULL, INDEX idx_benefit_offer (offer_id)
);

CREATE TABLE career_offer_work_conditions (
  id BIGINT PRIMARY KEY, offer_id BIGINT NOT NULL, weekly_hours DOUBLE, days_per_week DOUBLE,
  schedule_type VARCHAR(24), overtime_paid BOOLEAN, overtime_notes VARCHAR(500), night_shift BOOLEAN,
  remote_days_per_week DOUBLE, commute_minutes_one_way INT, cross_border BOOLEAN, annual_leave_days DOUBLE,
  created_at DATETIME NOT NULL, updated_at DATETIME NOT NULL, UNIQUE INDEX idx_work_offer (offer_id)
);

CREATE TABLE career_offer_region_profiles (
  id BIGINT PRIMARY KEY, offer_id BIGINT NOT NULL, rule_city VARCHAR(16), custom_base_min DOUBLE,
  custom_base_max DOUBLE, custom_hf_min DOUBLE, custom_hf_max DOUBLE, social_base_override DOUBLE,
  housing_fund_rate DOUBLE, special_deductions_annual DOUBLE, hk_allowances DOUBLE, hk_other_deductions DOUBLE,
  residency VARCHAR(16), work_permit_type VARCHAR(16), work_permit_status VARCHAR(24),
  employer_quota_confirmed BOOLEAN, permit_notes VARCHAR(1000), created_at DATETIME NOT NULL,
  updated_at DATETIME NOT NULL, UNIQUE INDEX idx_region_offer (offer_id)
);

CREATE TABLE career_offer_scenarios (
  id BIGINT PRIMARY KEY, workspace_id VARCHAR(64) NOT NULL, name VARCHAR(80) NOT NULL,
  base_currency CHAR(3), costs_json MEDIUMTEXT, created_at DATETIME NOT NULL, updated_at DATETIME NOT NULL,
  INDEX idx_scenario_ws (workspace_id)
);

CREATE TABLE career_offer_weight_profiles (
  id BIGINT PRIMARY KEY, workspace_id VARCHAR(64) NOT NULL, name VARCHAR(80) NOT NULL,
  weights_json MEDIUMTEXT, created_at DATETIME NOT NULL, updated_at DATETIME NOT NULL,
  INDEX idx_weight_ws (workspace_id)
);

CREATE TABLE career_offer_comparisons (
  id BIGINT PRIMARY KEY, workspace_id VARCHAR(64) NOT NULL, title VARCHAR(200), as_of DATE NOT NULL,
  fx_snapshot_id BIGINT, scenario_id BIGINT, weight_profile_id BIGINT, rule_codes VARCHAR(1000),
  input_json MEDIUMTEXT, result_json MEDIUMTEXT, advice_json MEDIUMTEXT,
  created_at DATETIME NOT NULL, updated_at DATETIME NOT NULL, INDEX idx_comparison_ws (workspace_id)
);

CREATE TABLE career_offer_rule_versions (
  id BIGINT PRIMARY KEY, code VARCHAR(64) NOT NULL, name VARCHAR(200), region VARCHAR(32) NOT NULL,
  item_kind VARCHAR(32) NOT NULL, city VARCHAR(32), effective_from DATE NOT NULL, effective_to DATE,
  params_json MEDIUMTEXT, to_verify_json MEDIUMTEXT, created_at DATETIME NOT NULL, updated_at DATETIME NOT NULL,
  UNIQUE INDEX idx_rule_code (code)
);

CREATE TABLE career_offer_rule_sources (
  id BIGINT PRIMARY KEY, rule_code VARCHAR(64) NOT NULL, title VARCHAR(400) NOT NULL,
  publisher VARCHAR(200), url VARCHAR(1000) NOT NULL, published VARCHAR(32),
  created_at DATETIME NOT NULL, updated_at DATETIME NOT NULL, INDEX idx_source_rule (rule_code)
);

CREATE TABLE career_offer_fx_snapshots (
  id BIGINT PRIMARY KEY, workspace_id VARCHAR(64), code VARCHAR(64), as_of DATE NOT NULL,
  rates_json MEDIUMTEXT, source VARCHAR(500), is_manual BOOLEAN NOT NULL,
  created_at DATETIME NOT NULL, updated_at DATETIME NOT NULL, INDEX idx_fx_ws (workspace_id)
);

CREATE TABLE career_offer_source_files (
  id BIGINT PRIMARY KEY, workspace_id VARCHAR(64) NOT NULL, file_name VARCHAR(255), mime_type VARCHAR(100),
  kind VARCHAR(16), size_bytes BIGINT, sha256 VARCHAR(64), text_excerpt MEDIUMTEXT,
  created_at DATETIME NOT NULL, updated_at DATETIME NOT NULL, INDEX idx_file_ws (workspace_id)
);

CREATE TABLE career_offer_ai_extractions (
  id BIGINT PRIMARY KEY, workspace_id VARCHAR(64) NOT NULL, source_file_id BIGINT, model VARCHAR(64),
  status VARCHAR(16) NOT NULL, overall_confidence DOUBLE, result_json MEDIUMTEXT, applied_offer_id BIGINT,
  created_at DATETIME NOT NULL, updated_at DATETIME NOT NULL, INDEX idx_extraction_ws (workspace_id)
);
