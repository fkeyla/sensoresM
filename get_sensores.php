<?php
header('Content-Type: application/json');

$host = 'localhost';
$dbname = 'condominio_db';
$user = 'admin_user';
$pass = 'admin_user';

try {
    $pdo = new PDO("mysql:host=$host;dbname=$dbname;charset=utf8", $user, $pass);
    $pdo->setAttribute(PDO::ATTR_ERRMODE, PDO::ERRMODE_EXCEPTION);
} catch (PDOException $e) {
    echo json_encode(['success' => false, 'message' => 'Error de conexión']);
    exit;
}

$id_usuario = $_POST['id_usuario'] ?? null;

if (!$id_usuario) {
    echo json_encode(['success' => false, 'message' => 'ID de usuario requerido']);
    exit;
}

try {
    // Obtener rol y departamento del usuario
    $stmtUser = $pdo->prepare("SELECT rol, id_departamento FROM usuarios WHERE id_usuario = ?");
    $stmtUser->execute([$id_usuario]);
    $userData = $stmtUser->fetch(PDO::FETCH_ASSOC);

    if (!$userData) {
        echo json_encode(['success' => false, 'message' => 'Usuario no encontrado']);
        exit;
    }

    $rol = $userData['rol'];
    $id_departamento = $userData['id_departamento'];

    // Consulta según rol
    if ($rol === 'ADMINISTRADOR') {
        // Admin ve todos los sensores de su departamento
        $sql = "SELECT s.id_sensor, s.codigo_sensor, s.tipo, s.estado, s.id_usuario,
                       u.nombre AS nombre_usuario, u.email AS email_usuario
                FROM sensores s
                LEFT JOIN usuarios u ON s.id_usuario = u.id_usuario
                WHERE s.id_departamento = ?
                ORDER BY s.codigo_sensor ASC";
        $stmt = $pdo->prepare($sql);
        $stmt->execute([$id_departamento]);
    } else {
        // Operador solo ve sus propios sensores
        $sql = "SELECT s.id_sensor, s.codigo_sensor, s.tipo, s.estado, s.id_usuario,
                       u.nombre AS nombre_usuario, u.email AS email_usuario
                FROM sensores s
                LEFT JOIN usuarios u ON s.id_usuario = u.id_usuario
                WHERE s.id_usuario = ?
                ORDER BY s.codigo_sensor ASC";
        $stmt = $pdo->prepare($sql);
        $stmt->execute([$id_usuario]);
    }

    $sensores = $stmt->fetchAll(PDO::FETCH_ASSOC);

    echo json_encode([
        'success' => true,
        'sensores' => $sensores,
        'total' => count($sensores)
    ]);

} catch (PDOException $e) {
    echo json_encode(['success' => false, 'message' => 'Error: ' . $e->getMessage()]);
}
?>
