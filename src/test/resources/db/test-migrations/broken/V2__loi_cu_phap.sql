-- Câu đầu chạy được, câu sau sai cú pháp → cả migration phải rollback, t_bad không được tồn tại.
CREATE TABLE t_bad (id INT);
SELEC 1;
