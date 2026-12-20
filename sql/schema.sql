CREATE DATABASE IF NOT EXISTS warehouse_course CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
USE warehouse_course;

CREATE TABLE roles (
  id TINYINT PRIMARY KEY,
  code VARCHAR(20) NOT NULL UNIQUE,
  title VARCHAR(80) NOT NULL
);
CREATE TABLE users (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  login VARCHAR(80) NOT NULL UNIQUE,
  salt VARBINARY(16) NOT NULL,
  password_hash VARBINARY(32) NOT NULL,
  role_id TINYINT NOT NULL,
  active BOOLEAN NOT NULL DEFAULT TRUE,
  CONSTRAINT fk_users_role FOREIGN KEY(role_id) REFERENCES roles(id)
);
CREATE TABLE suppliers (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  name VARCHAR(160) NOT NULL UNIQUE,
  email VARCHAR(160),
  active BOOLEAN NOT NULL DEFAULT TRUE
);
CREATE TABLE warehouses (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  name VARCHAR(120) NOT NULL UNIQUE,
  active BOOLEAN NOT NULL DEFAULT TRUE
);
CREATE TABLE products (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  sku VARCHAR(40) NOT NULL UNIQUE,
  name VARCHAR(160) NOT NULL,
  unit VARCHAR(20) NOT NULL,
  minimum_qty INT NOT NULL DEFAULT 0 CHECK(minimum_qty >= 0),
  supplier_id BIGINT,
  active BOOLEAN NOT NULL DEFAULT TRUE,
  CONSTRAINT fk_product_supplier FOREIGN KEY(supplier_id) REFERENCES suppliers(id)
);
CREATE TABLE inventory (
  warehouse_id BIGINT NOT NULL,
  product_id BIGINT NOT NULL,
  qty INT NOT NULL DEFAULT 0 CHECK(qty >= 0),
  reserved_qty INT NOT NULL DEFAULT 0 CHECK(reserved_qty >= 0),
  PRIMARY KEY(warehouse_id, product_id),
  CONSTRAINT fk_inv_warehouse FOREIGN KEY(warehouse_id) REFERENCES warehouses(id),
  CONSTRAINT fk_inv_product FOREIGN KEY(product_id) REFERENCES products(id),
  CONSTRAINT ck_reserved CHECK(reserved_qty <= qty)
);
CREATE TABLE documents (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  doc_type ENUM('RECEIPT','ISSUE','TRANSFER','RESERVE','RELEASE') NOT NULL,
  status ENUM('DRAFT','APPROVED','CANCELLED') NOT NULL DEFAULT 'DRAFT',
  warehouse_id BIGINT NOT NULL,
  target_warehouse_id BIGINT,
  partner VARCHAR(160) NOT NULL,
  created_by BIGINT NOT NULL,
  approved_by BIGINT,
  created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  approved_at TIMESTAMP NULL,
  CONSTRAINT fk_doc_warehouse FOREIGN KEY(warehouse_id) REFERENCES warehouses(id),
  CONSTRAINT fk_doc_target FOREIGN KEY(target_warehouse_id) REFERENCES warehouses(id),
  CONSTRAINT fk_doc_creator FOREIGN KEY(created_by) REFERENCES users(id),
  CONSTRAINT fk_doc_approver FOREIGN KEY(approved_by) REFERENCES users(id)
);
CREATE TABLE document_lines (
  document_id BIGINT NOT NULL,
  line_no INT NOT NULL,
  product_id BIGINT NOT NULL,
  qty INT NOT NULL CHECK(qty > 0),
  PRIMARY KEY(document_id,line_no),
  CONSTRAINT fk_line_doc FOREIGN KEY(document_id) REFERENCES documents(id),
  CONSTRAINT fk_line_product FOREIGN KEY(product_id) REFERENCES products(id)
);
CREATE TABLE movements (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  document_id BIGINT NOT NULL,
  warehouse_id BIGINT NOT NULL,
  product_id BIGINT NOT NULL,
  delta_qty INT NOT NULL,
  created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT fk_move_doc FOREIGN KEY(document_id) REFERENCES documents(id),
  CONSTRAINT fk_move_warehouse FOREIGN KEY(warehouse_id) REFERENCES warehouses(id),
  CONSTRAINT fk_move_product FOREIGN KEY(product_id) REFERENCES products(id)
);
CREATE TABLE audit_events (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  user_id BIGINT NOT NULL,
  action_code VARCHAR(40) NOT NULL,
  entity_id BIGINT,
  created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT fk_audit_user FOREIGN KEY(user_id) REFERENCES users(id)
);

INSERT IGNORE INTO roles(id,code,title) VALUES
 (1,'ADMIN','Администратор'),(2,'CLERK','Кладовщик'),(3,'MANAGER','Руководитель');
INSERT IGNORE INTO suppliers(id,name,email) VALUES (1,'Пример поставщика','demo@example.invalid');
INSERT IGNORE INTO warehouses(id,name) VALUES (1,'Основной склад'),(2,'Резервный склад');
INSERT IGNORE INTO products(id,sku,name,unit,minimum_qty,supplier_id) VALUES
 (1,'SKU-101','Бумага A4','пач.',20,1),
 (2,'SKU-102','Картридж для принтера','шт.',6,1),
 (3,'SKU-103','Папка-регистратор','шт.',10,1),
 (4,'SKU-104','Маркер перманентный','шт.',12,1);
INSERT IGNORE INTO inventory(warehouse_id,product_id,qty) VALUES
 (1,1,42),(1,2,4),(1,3,18),(1,4,7),(2,1,0),(2,2,0),(2,3,0),(2,4,0);
