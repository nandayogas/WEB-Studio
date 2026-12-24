<?php
// Situs uji Fase 8: setiap kunjungan menambah satu baris di database aktif.
$path = getenv('SQLITE_PATH');
if (!$path) {
    http_response_code(500);
    exit('SQLITE_PATH belum diisi. Buat dan aktifkan database dulu.');
}
$db = new PDO('sqlite:' . $path);
$db->setAttribute(PDO::ATTR_ERRMODE, PDO::ERRMODE_EXCEPTION);
$db->exec('CREATE TABLE IF NOT EXISTS visits (id INTEGER PRIMARY KEY, at TEXT)');
$db->exec("INSERT INTO visits (at) VALUES (datetime('now'))");
echo 'Jumlah kunjungan: ' . $db->query('SELECT COUNT(*) FROM visits')->fetchColumn();
