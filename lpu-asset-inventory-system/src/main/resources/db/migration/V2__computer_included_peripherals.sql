ALTER TABLE computer_specifications
    ADD COLUMN includes_mouse BOOLEAN NOT NULL DEFAULT FALSE,
    ADD COLUMN includes_keyboard BOOLEAN NOT NULL DEFAULT FALSE,
    ADD COLUMN includes_monitor BOOLEAN NOT NULL DEFAULT FALSE;

ALTER TABLE computer_specifications
    ADD CONSTRAINT ck_computer_aio_no_separate_monitor
        CHECK (form_factor <> 'AIO' OR includes_monitor = FALSE);
