-- Which step the analysis is in, shown on the waiting screen (SPEC 6.7).
alter table analysis_jobs add column stage varchar(20);

-- Full metric snapshot (word count, span, confidence, ...) so a score can be re-derived during calibration.
alter table attempt_metrics add column summary jsonb;

-- On-device camera ratios sent with submit (SPEC 4.2, 8: numbers only, never images).
alter table attempts add column camera_metrics jsonb;
