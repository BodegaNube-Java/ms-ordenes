CREATE TABLE ordenes (
    id VARCHAR(255) NOT NULL,
    codigo_pedido VARCHAR(255) NOT NULL,
    comercio_id VARCHAR(255) NOT NULL,
    estado VARCHAR(255) NOT NULL,
    numero_seguimiento VARCHAR(255),
    version BIGINT,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL,
    updated_at TIMESTAMP WITHOUT TIME ZONE,
    CONSTRAINT pk_ordenes PRIMARY KEY (id),
    CONSTRAINT uk_codigo_pedido UNIQUE (codigo_pedido, comercio_id)
);

CREATE TABLE item_orden (
    id VARCHAR(255) NOT NULL,
    producto_id VARCHAR(255) NOT NULL,
    cantidad INTEGER NOT NULL,
    orden_id VARCHAR(255),
    CONSTRAINT pk_item_orden PRIMARY KEY (id),
    CONSTRAINT fk_item_orden_orden FOREIGN KEY (orden_id) REFERENCES ordenes (id)
);