ALTER TABLE computer_specifications
    DROP CONSTRAINT ck_computer_aio_no_separate_monitor;

ALTER TABLE computer_specifications
    DROP COLUMN includes_mouse,
    DROP COLUMN includes_keyboard,
    DROP COLUMN includes_monitor;
