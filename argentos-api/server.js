require('dotenv').config();
const express = require('express');
const cors = require('cors');
const { Pool } = require('pg');
const swaggerUi = require('swagger-ui-express');

const app = express();
app.use(cors());
app.use(express.json());

const swaggerSpec = {
    openapi: '3.0.0',
    info: { title: 'Argentos API', version: '1.0.0' },
    paths: {
        '/api/v1/health': {
            get: {
                summary: 'Salud del servicio',
                responses: { 200: { description: 'OK' } }
            }
        },
        '/api/v1/users': {
            get: {
                summary: 'Listar usuarios',
                responses: { 200: { description: 'Lista de usuarios' } }
            }
        },
        '/api/v1/auth/login': {
            post: {
                summary: 'Login de usuario',
                requestBody: {
                    required: true,
                    content: {
                        'application/json': {
                            schema: {
                                type: 'object',
                                required: ['email', 'password'],
                                properties: {
                                    email: { type: 'string', example: 'user@test.com' },
                                    password: { type: 'string', example: '111111' }
                                }
                            }
                        }
                    }
                },
                responses: {
                    200: { description: 'OK' },
                    401: { description: 'Inválido' }
                }
            }
        }
    }
};

app.use('/api-docs', swaggerUi.serve, swaggerUi.setup(swaggerSpec));

const pool = new Pool({
    connectionString: process.env.DATABASE_URL,
    ssl: { rejectUnauthorized: false }
});

// Salud del servicio
app.get('/api/v1/health', async (_req, res) => {
    try {
        await pool.query('SELECT 1');
        res.json({ ok: true, db: 'Argentos / NeonDB' });
    } catch (err) {
        res.status(500).json({ ok: false, error: err.message });
    }
});

// ---------- USUARIOS Y ROLES ----------
app.get('/api/v1/users', async (_req, res) => {
    try {
        const { rows } = await pool.query(
            'SELECT email, role, display_name, is_google FROM usuarios ORDER BY email ASC'
        );
        res.json(rows);
    } catch (err) {
        res.status(500).json({ error: err.message });
    }
});

app.post('/api/v1/users/register', async (req, res) => {
    const { email, password = '', role = 'Vendedor', display_name = '', is_google = false } = req.body;
    if (!email) return res.status(400).json({ error: 'email requerido' });
    try {
        const { rows } = await pool.query(
            `INSERT INTO usuarios (email, password, role, display_name, is_google)
             VALUES ($1, $2, $3, $4, $5)
             ON CONFLICT (email) DO UPDATE SET
               is_google = EXCLUDED.is_google,
               display_name = CASE WHEN EXCLUDED.display_name <> '' THEN EXCLUDED.display_name ELSE usuarios.display_name END
             RETURNING email, role, display_name, is_google`,
            [email.trim().toLowerCase(), password, role, display_name, is_google]
        );
        res.status(201).json(rows[0]);
    } catch (err) {
        res.status(500).json({ error: err.message });
    }
});

app.post('/api/v1/auth/login', async (req, res) => {
    const { email, password } = req.body;
    if (!email || !password) {
        return res.status(400).json({ error: 'email y password requeridos' });
    }
    try {
        const { rows } = await pool.query(
            `SELECT email, role, display_name, is_google
             FROM usuarios
             WHERE LOWER(email) = LOWER($1) AND password = $2`,
            [email.trim(), password.trim()]
        );
        if (rows.length === 0) {
            return res.status(401).json({ error: 'Credenciales inválidas' });
        }
        res.json(rows[0]);
    } catch (err) {
        res.status(500).json({ error: err.message });
    }
});

// POST /api/v1/auth/reset-password  (o PATCH /api/v1/users/password)
app.post('/api/v1/auth/reset-password', async (req, res) => {
    try {
        const email = String(req.body.email || '').trim().toLowerCase();
        const newPassword = String(req.body.new_password || req.body.password || '').trim();

        if (!email || !newPassword) {
            return res.status(400).json({ error: 'Correo y nueva contraseña requeridos.' });
        }

        const result = await pool.query(
            `UPDATE usuarios
             SET password = $1
             WHERE LOWER(email) = $2
             RETURNING email, role, display_name, is_google`,
            [newPassword, email]
        );

        if (result.rowCount === 0) {
            return res.status(404).json({ error: 'Usuario no encontrado en la base de datos.' });
        }

        return res.status(200).json({ ok: true, user: result.rows[0] });
    } catch (err) {
        console.error('Error en reset-password:', err);
        return res.status(500).json({ error: 'Error interno al restablecer contraseña.' });
    }
});

app.patch('/api/v1/users/profile', async (req, res) => {
    const currentEmail = String(req.body.current_email || req.body.email || '').trim().toLowerCase();
    const newEmail = String(req.body.new_email || currentEmail).trim().toLowerCase();
    const displayName = String(req.body.display_name || '').trim();
    const avatarUrl = String(req.body.avatar_url || '').trim();

    if (!currentEmail || !newEmail || !displayName) {
        return res.status(400).json({ error: 'current_email, new_email y display_name requeridos' });
    }

    try {
        if (newEmail !== currentEmail) {
            const exists = await pool.query(
                'SELECT 1 FROM usuarios WHERE LOWER(email) = $1',
                [newEmail]
            );
            if (exists.rowCount > 0) {
                return res.status(409).json({ error: 'Ese correo ya está en uso' });
            }
        }

        const { rows } = await pool.query(
            `UPDATE usuarios
             SET email = $2,
                 display_name = $3,
                 avatar_url = CASE WHEN $4 <> '' THEN $4 ELSE avatar_url END
             WHERE LOWER(email) = $1
                 RETURNING email, role, display_name, is_google, avatar_url`,
            [currentEmail, newEmail, displayName, avatarUrl]
        );

        if (rows.length === 0) {
            return res.status(404).json({ error: 'Usuario no encontrado' });
        }
        res.json(rows[0]);
    } catch (err) {
        res.status(500).json({ error: err.message });
    }
});

app.put('/api/v1/users/role', async (req, res) => {
    const { email, role } = req.body;
    if (!email || !role) return res.status(400).json({ error: 'email y role requeridos' });
    try {
        const { rows } = await pool.query(
            'UPDATE usuarios SET role = $2 WHERE LOWER(email) = LOWER($1) RETURNING email, role',
            [email.trim(), role]
        );
        if (rows.length === 0) return res.status(404).json({ error: 'Usuario no encontrado' });
        res.json(rows[0]);
    } catch (err) {
        res.status(500).json({ error: err.message });
    }
});

// ---------- PEDIDOS ----------
app.get('/api/v1/orders', async (_req, res) => {
    try {
        const { rows } = await pool.query('SELECT * FROM pedidos ORDER BY id DESC');
        res.json(rows);
    } catch (err) {
        res.status(500).json({ error: err.message });
    }
});

app.post('/api/v1/orders', async (req, res) => {
    const { id, client_name, product_name, quantity = 1, total = 0, priority = 'Normal', status = 'Pendiente', date } = req.body;
    try {
        const { rows } = await pool.query(
            `INSERT INTO pedidos (id, client_name, product_name, quantity, total, priority, status, date)
             VALUES ($1, $2, $3, $4, $5, $6, $7, $8)
             ON CONFLICT (id) DO UPDATE SET
               status = EXCLUDED.status,
               priority = EXCLUDED.priority,
               total = EXCLUDED.total
             RETURNING *`,
            [id, client_name, product_name, quantity, total, priority, status, date]
        );
        res.status(201).json(rows[0]);
    } catch (err) {
        res.status(500).json({ error: err.message });
    }
});

app.post('/api/v1/orders', async (req, res) => {
    const {
        id,
        client_name,
        product_name,
        quantity = 1,
        total = 0,
        priority = 'Normal',
        status = 'Pendiente',
        date
    } = req.body;
    try {
        const { rows } = await pool.query(
            `INSERT INTO pedidos (id, client_name, product_name, quantity, total, priority, status, date)
             VALUES ($1, $2, $3, $4, $5, $6, $7, $8)
             ON CONFLICT (id) DO UPDATE SET
               client_name = COALESCE(EXCLUDED.client_name, pedidos.client_name),
               product_name = COALESCE(EXCLUDED.product_name, pedidos.product_name),
               quantity = COALESCE(EXCLUDED.quantity, pedidos.quantity),
               status = EXCLUDED.status,
               priority = EXCLUDED.priority,
               total = EXCLUDED.total,
               date = COALESCE(EXCLUDED.date, pedidos.date)
             RETURNING *`,
            [id, client_name, product_name, quantity, total, priority, status, date]
        );
        res.status(201).json(rows[0]);
    } catch (err) {
        res.status(500).json({ error: err.message });
    }
});

app.delete('/api/v1/orders/:id', async (req, res) => {
    try {
        const result = await pool.query('DELETE FROM pedidos WHERE id = $1', [req.params.id]);
        if (result.rowCount === 0) {
            return res.status(404).json({ deleted: false, error: 'Pedido no encontrado' });
        }
        res.json({ deleted: true, id: req.params.id });
    } catch (err) {
        res.status(500).json({ error: err.message });
    }
});

app.patch('/api/v1/orders/:id/priority', async (req, res) => {
    const { priority } = req.body;
    try {
        const { rows } = await pool.query(
            'UPDATE pedidos SET priority = $2 WHERE id = $1 RETURNING *',
            [req.params.id, priority]
        );
        if (rows.length === 0) return res.status(404).json({ error: 'Pedido no encontrado' });
        res.json(rows[0]);
    } catch (err) {
        res.status(500).json({ error: err.message });
    }
});

app.delete('/api/v1/orders/:id', async (req, res) => {
    try {
        await pool.query('DELETE FROM pedidos WHERE id = $1', [req.params.id]);
        res.json({ deleted: true });
    } catch (err) {
        res.status(500).json({ error: err.message });
    }
});

// ---------- ENTREGAS ----------
app.get('/api/v1/deliveries', async (_req, res) => {
    try {
        const { rows } = await pool.query('SELECT * FROM entregas ORDER BY id DESC');
        res.json(rows);
    } catch (err) {
        res.status(500).json({ error: err.message });
    }
});

app.post('/api/v1/deliveries', async (req, res) => {
    const {
        id,
        order_id,
        recipient,
        address,
        driver = 'Operador Demo',
        status = 'Pendiente',
        scheduled_time = '10:30'
    } = req.body;
    try {
        const { rows } = await pool.query(
            `INSERT INTO entregas (id, order_id, recipient, address, driver, status, scheduled_time)
             VALUES ($1, $2, $3, $4, $5, $6, $7)
             ON CONFLICT (id) DO UPDATE SET
               order_id = EXCLUDED.order_id,
               recipient = EXCLUDED.recipient,
               address = EXCLUDED.address,
               driver = EXCLUDED.driver,
               status = EXCLUDED.status,
               scheduled_time = EXCLUDED.scheduled_time
             RETURNING *`,
            [id, order_id, recipient, address, driver, status, scheduled_time]
        );
        res.status(201).json(rows[0]);
    } catch (err) {
        res.status(500).json({ error: err.message });
    }
});

app.delete('/api/v1/deliveries/:id', async (req, res) => {
    try {
        const result = await pool.query('DELETE FROM entregas WHERE id = $1', [req.params.id]);
        if (result.rowCount === 0) {
            return res.status(404).json({ deleted: false, error: 'Entrega no encontrada' });
        }
        res.json({ deleted: true, id: req.params.id });
    } catch (err) {
        res.status(500).json({ error: err.message });
    }
});


app.patch('/api/v1/deliveries/:id/dispatch', async (req, res) => {
    const { driver, scheduled_time, status } = req.body;
    try {
        const { rows } = await pool.query(
            `UPDATE entregas
             SET driver = COALESCE($2, driver),
                 scheduled_time = COALESCE($3, scheduled_time),
                 status = COALESCE($4, status)
             WHERE id = $1
             RETURNING *`,
            [req.params.id, driver, scheduled_time, status]
        );
        if (rows.length === 0) return res.status(404).json({ error: 'Entrega no encontrada' });
        res.json(rows[0]);
    } catch (err) {
        res.status(500).json({ error: err.message });
    }
});

const PORT = process.env.PORT || 3000;
app.listen(PORT, () => console.log(`Argentos API corriendo en puerto ${PORT}`));