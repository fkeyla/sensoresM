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
    echo json_encode(['success' => false, 'message' => 'Error de conexión a la base de datos']);
    exit;
}

$id_sensor = $_POST['id_sensor'] ?? null;
$estado = $_POST['estado'] ?? null;
$id_usuario = $_POST['id_usuario'] ?? null;

if (!$id_sensor) {
    echo json_encode(['success' => false, 'message' => 'ID de sensor requerido']);
    exit;
}

try {
    // Construir query dinámicamente según los campos proporcionados
    $campos = [];
    $params = [':id_sensor' => $id_sensor];

    if ($estado !== null) {
        $campos[] = "estado = :estado";
        $params[':estado'] = $estado;
    }

    if ($id_usuario !== null) {
        $campos[] = "id_usuario = :id_usuario";
        $params[':id_usuario'] = $id_usuario;
    }

    if (empty($campos)) {
        echo json_encode(['success' => false, 'message' => 'No se proporcionaron campos para actualizar']);
        exit;
    }

    $sql = "UPDATE sensores SET " . implode(", ", $campos) . " WHERE id_sensor = :id_sensor";
    $stmt = $pdo->prepare($sql);
    $stmt->execute($params);

    if ($stmt->rowCount() > 0) {
        echo json_encode([
            'success' => true,
            'message' => 'Sensor actualizado correctamente'
        ]);
    } else {
        // Puede que no haya cambios pero igual fue exitoso
        echo json_encode([
            'success' => true,
            'message' => 'No hubo cambios en el sensor'
        ]);
    }

} catch (PDOException $e) {
    echo json_encode(['success' => false, 'message' => 'Error al actualizar: ' . $e->getMessage()]);
}
?>
