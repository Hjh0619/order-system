const path = require('path');
const express = require('express');
const sqlite3 = require('sqlite3').verbose();

const app = express();
const PORT = process.env.PORT || 3000;

// 初始化数据库
const dbPath = path.join(__dirname, 'orders.db');
const db = new sqlite3.Database(dbPath);

db.serialize(() => {
  db.run(`
    CREATE TABLE IF NOT EXISTS orders (
      id INTEGER PRIMARY KEY AUTOINCREMENT,
      customer_name TEXT NOT NULL,
      address TEXT NOT NULL,
      phone TEXT NOT NULL,
      created_at TEXT NOT NULL
    )
  `);
});

app.use(express.json());
app.use(express.static(path.join(__dirname, 'public')));

// 用户端：根据手机号查询订单
app.get('/api/orders', (req, res) => {
  const { phone } = req.query;
  if (!phone) {
    return res.status(400).json({ error: '缺少手机号码' });
  }

  const sql = 'SELECT * FROM orders WHERE phone = ? ORDER BY created_at DESC';
  db.all(sql, [phone], (err, rows) => {
    if (err) {
      console.error(err);
      return res.status(500).json({ error: '服务器错误' });
    }
    res.json({ orders: rows });
  });
});

// 管理员：获取所有订单
app.get('/api/admin/orders', (req, res) => {
  const sql = 'SELECT * FROM orders ORDER BY created_at DESC';
  db.all(sql, [], (err, rows) => {
    if (err) {
      console.error(err);
      return res.status(500).json({ error: '服务器错误' });
    }
    res.json({ orders: rows });
  });
});

// 管理员：新增订单
app.post('/api/admin/orders', (req, res) => {
  const { customer_name, address, phone, created_at } = req.body;

  if (!customer_name || !address || !phone) {
    return res.status(400).json({ error: '缺少必要字段' });
  }

  const createdAt = created_at || new Date().toISOString();
  const sql =
    'INSERT INTO orders (customer_name, address, phone, created_at) VALUES (?, ?, ?, ?)';
  db.run(sql, [customer_name, address, phone, createdAt], function (err) {
    if (err) {
      console.error(err);
      return res.status(500).json({ error: '服务器错误' });
    }
    res.status(201).json({
      id: this.lastID,
      customer_name,
      address,
      phone,
      created_at: createdAt
    });
  });
});

// 管理员：更新订单
app.put('/api/admin/orders/:id', (req, res) => {
  const { id } = req.params;
  const { customer_name, address, phone, created_at } = req.body;

  if (!customer_name || !address || !phone || !created_at) {
    return res.status(400).json({ error: '缺少必要字段' });
  }

  const sql =
    'UPDATE orders SET customer_name = ?, address = ?, phone = ?, created_at = ? WHERE id = ?';
  db.run(
    sql,
    [customer_name, address, phone, created_at, id],
    function (err) {
      if (err) {
        console.error(err);
        return res.status(500).json({ error: '服务器错误' });
      }
      if (this.changes === 0) {
        return res.status(404).json({ error: '订单不存在' });
      }
      res.json({ id, customer_name, address, phone, created_at });
    }
  );
});

// 管理员：删除订单
app.delete('/api/admin/orders/:id', (req, res) => {
  const { id } = req.params;
  const sql = 'DELETE FROM orders WHERE id = ?';
  db.run(sql, [id], function (err) {
    if (err) {
      console.error(err);
      return res.status(500).json({ error: '服务器错误' });
    }
    if (this.changes === 0) {
      return res.status(404).json({ error: '订单不存在' });
    }
    res.status(204).end();
  });
});

app.listen(PORT, () => {
  console.log(`Server is running at http://localhost:${PORT}`);
});
