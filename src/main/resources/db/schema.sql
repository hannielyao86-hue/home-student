CREATE TABLE IF NOT EXISTS utilisateur (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    email VARCHAR(254) NOT NULL,
    mot_de_passe_hash CHAR(60) NOT NULL,
    role VARCHAR(16) NOT NULL,
    actif TINYINT(1) NOT NULL DEFAULT 1,
    statut_approbation VARCHAR(16) NOT NULL DEFAULT 'APPROUVE',
    tentatives_echouees INT NOT NULL DEFAULT 0,
    verrouille_jusqua DATETIME(6) NULL,
    derniere_connexion DATETIME(6) NULL,
    cree_le TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    modifie_le TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uq_utilisateur_email (email),
    CONSTRAINT chk_utilisateur_role
        CHECK (role IN ('ETUDIANT', 'GESTIONNAIRE', 'ADMIN')),
    CONSTRAINT chk_utilisateur_actif CHECK (actif IN (0, 1)),
    CONSTRAINT chk_utilisateur_approbation
        CHECK (statut_approbation IN ('EN_ATTENTE', 'APPROUVE', 'REFUSE')),
    CONSTRAINT chk_utilisateur_tentatives CHECK (tentatives_echouees >= 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS etudiant (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    utilisateur_id BIGINT UNSIGNED NOT NULL,
    numero_etudiant VARCHAR(40) NULL,
    prenom VARCHAR(100) NOT NULL,
    nom VARCHAR(100) NOT NULL,
    telephone VARCHAR(40) NULL,
    date_naissance DATE NULL,
    adresse VARCHAR(500) NULL,
    cree_le TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uq_etudiant_utilisateur (utilisateur_id),
    UNIQUE KEY uq_etudiant_numero (numero_etudiant),
    CONSTRAINT fk_etudiant_utilisateur FOREIGN KEY (utilisateur_id)
        REFERENCES utilisateur (id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS gestionnaire (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    utilisateur_id BIGINT UNSIGNED NOT NULL,
    prenom VARCHAR(100) NOT NULL,
    nom VARCHAR(100) NOT NULL,
    telephone VARCHAR(40) NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uq_gestionnaire_utilisateur (utilisateur_id),
    CONSTRAINT fk_gestionnaire_utilisateur FOREIGN KEY (utilisateur_id)
        REFERENCES utilisateur (id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS batiment (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    nom VARCHAR(160) NOT NULL,
    adresse VARCHAR(500) NOT NULL,
    nombre_etages INT NOT NULL DEFAULT 1,
    actif TINYINT(1) NOT NULL DEFAULT 1,
    PRIMARY KEY (id),
    UNIQUE KEY uq_batiment_nom (nom),
    CONSTRAINT chk_batiment_etages CHECK (nombre_etages > 0),
    CONSTRAINT chk_batiment_actif CHECK (actif IN (0, 1))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS chambre (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    batiment_id BIGINT UNSIGNED NOT NULL,
    numero VARCHAR(40) NOT NULL,
    etage INT NOT NULL DEFAULT 0,
    type_chambre VARCHAR(16) NOT NULL,
    capacite INT NOT NULL,
    prix_mensuel DECIMAL(10, 2) NOT NULL,
    statut VARCHAR(16) NOT NULL DEFAULT 'LIBRE',
    photo VARCHAR(1000) NULL,
    description TEXT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uq_chambre_batiment_numero (batiment_id, numero),
    KEY idx_chambre_statut (statut),
    CONSTRAINT fk_chambre_batiment FOREIGN KEY (batiment_id)
        REFERENCES batiment (id) ON DELETE RESTRICT,
    CONSTRAINT chk_chambre_type CHECK (type_chambre IN ('SIMPLE', 'DOUBLE', 'STUDIO')),
    CONSTRAINT chk_chambre_capacite CHECK (capacite > 0),
    CONSTRAINT chk_chambre_prix CHECK (prix_mensuel >= 0),
    CONSTRAINT chk_chambre_statut CHECK (statut IN ('LIBRE', 'OCCUPEE', 'MAINTENANCE'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS equipement (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    nom VARCHAR(160) NOT NULL,
    description TEXT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uq_equipement_nom (nom)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS chambre_equipement (
    chambre_id BIGINT UNSIGNED NOT NULL,
    equipement_id BIGINT UNSIGNED NOT NULL,
    quantite INT NOT NULL DEFAULT 1,
    PRIMARY KEY (chambre_id, equipement_id),
    CONSTRAINT fk_chambre_equipement_chambre FOREIGN KEY (chambre_id)
        REFERENCES chambre (id) ON DELETE CASCADE,
    CONSTRAINT fk_chambre_equipement_equipement FOREIGN KEY (equipement_id)
        REFERENCES equipement (id) ON DELETE RESTRICT,
    CONSTRAINT chk_chambre_equipement_quantite CHECK (quantite > 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS reservation (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    etudiant_id BIGINT UNSIGNED NOT NULL,
    chambre_id BIGINT UNSIGNED NOT NULL,
    date_debut DATE NOT NULL,
    date_fin DATE NOT NULL,
    occupants INT NOT NULL DEFAULT 1,
    statut VARCHAR(16) NOT NULL DEFAULT 'EN_ATTENTE',
    motif_refus VARCHAR(1000) NULL,
    cree_le TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_reservation_chambre_dates (chambre_id, date_debut, date_fin, statut),
    KEY idx_reservation_etudiant (etudiant_id, statut),
    CONSTRAINT fk_reservation_etudiant FOREIGN KEY (etudiant_id)
        REFERENCES etudiant (id) ON DELETE RESTRICT,
    CONSTRAINT fk_reservation_chambre FOREIGN KEY (chambre_id)
        REFERENCES chambre (id) ON DELETE RESTRICT,
    CONSTRAINT chk_reservation_dates CHECK (date_debut < date_fin),
    CONSTRAINT chk_reservation_occupants CHECK (occupants > 0),
    CONSTRAINT chk_reservation_statut
        CHECK (statut IN ('EN_ATTENTE', 'CONFIRMEE', 'REFUSEE', 'ANNULEE', 'TERMINEE'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS technicien (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    prenom VARCHAR(100) NOT NULL,
    nom VARCHAR(100) NOT NULL,
    telephone VARCHAR(40) NULL,
    specialite VARCHAR(160) NOT NULL,
    actif TINYINT(1) NOT NULL DEFAULT 1,
    PRIMARY KEY (id),
    CONSTRAINT chk_technicien_actif CHECK (actif IN (0, 1))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS incident (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    etudiant_id BIGINT UNSIGNED NOT NULL,
    chambre_id BIGINT UNSIGNED NOT NULL,
    technicien_id BIGINT UNSIGNED NULL,
    categorie VARCHAR(20) NOT NULL,
    description TEXT NOT NULL,
    photo VARCHAR(1000) NULL,
    priorite VARCHAR(12) NOT NULL DEFAULT 'NORMALE',
    statut VARCHAR(20) NOT NULL DEFAULT 'NOUVEAU',
    cree_le TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    modifie_le TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_incident_statut_priorite (statut, priorite, cree_le),
    CONSTRAINT fk_incident_etudiant FOREIGN KEY (etudiant_id)
        REFERENCES etudiant (id) ON DELETE RESTRICT,
    CONSTRAINT fk_incident_chambre FOREIGN KEY (chambre_id)
        REFERENCES chambre (id) ON DELETE RESTRICT,
    CONSTRAINT fk_incident_technicien FOREIGN KEY (technicien_id)
        REFERENCES technicien (id) ON DELETE SET NULL,
    CONSTRAINT chk_incident_categorie
        CHECK (categorie IN ('PLOMBERIE', 'ELECTRICITE', 'INTERNET', 'SECURITE', 'NETTOYAGE', 'AUTRE')),
    CONSTRAINT chk_incident_priorite CHECK (priorite IN ('BASSE', 'NORMALE', 'HAUTE', 'CRITIQUE')),
    CONSTRAINT chk_incident_statut
        CHECK (statut IN ('NOUVEAU', 'PRIS_EN_CHARGE', 'EN_COURS', 'RESOLU', 'REJETE'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS commentaire_incident (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    incident_id BIGINT UNSIGNED NOT NULL,
    utilisateur_id BIGINT UNSIGNED NOT NULL,
    commentaire TEXT NOT NULL,
    cree_le TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    CONSTRAINT fk_commentaire_incident FOREIGN KEY (incident_id)
        REFERENCES incident (id) ON DELETE CASCADE,
    CONSTRAINT fk_commentaire_utilisateur FOREIGN KEY (utilisateur_id)
        REFERENCES utilisateur (id) ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS paiement (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    etudiant_id BIGINT UNSIGNED NOT NULL,
    reservation_id BIGINT UNSIGNED NULL,
    periode CHAR(7) NOT NULL,
    montant_attendu DECIMAL(10, 2) NOT NULL,
    montant_paye DECIMAL(10, 2) NOT NULL DEFAULT 0,
    date_echeance DATE NOT NULL,
    date_paiement DATE NULL,
    statut VARCHAR(16) NOT NULL DEFAULT 'EN_ATTENTE',
    reference_recu VARCHAR(120) NULL,
    cree_le TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uq_paiement_recu (reference_recu),
    UNIQUE KEY uq_paiement_etudiant_periode (etudiant_id, periode),
    KEY idx_paiement_etudiant_periode (etudiant_id, periode),
    CONSTRAINT fk_paiement_etudiant FOREIGN KEY (etudiant_id)
        REFERENCES etudiant (id) ON DELETE RESTRICT,
    CONSTRAINT fk_paiement_reservation FOREIGN KEY (reservation_id)
        REFERENCES reservation (id) ON DELETE SET NULL,
    CONSTRAINT chk_paiement_montants CHECK (montant_attendu >= 0 AND montant_paye >= 0),
    CONSTRAINT chk_paiement_statut CHECK (statut IN ('EN_ATTENTE', 'PAYE', 'PARTIEL', 'EN_RETARD'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS notification (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    utilisateur_id BIGINT UNSIGNED NOT NULL,
    titre VARCHAR(200) NOT NULL,
    message TEXT NOT NULL,
    lue TINYINT(1) NOT NULL DEFAULT 0,
    cree_le TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_notification_utilisateur_lue (utilisateur_id, lue),
    CONSTRAINT fk_notification_utilisateur FOREIGN KEY (utilisateur_id)
        REFERENCES utilisateur (id) ON DELETE CASCADE,
    CONSTRAINT chk_notification_lue CHECK (lue IN (0, 1))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS annonce (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    gestionnaire_id BIGINT UNSIGNED NOT NULL,
    titre VARCHAR(200) NOT NULL,
    contenu TEXT NOT NULL,
    publiee TINYINT(1) NOT NULL DEFAULT 0,
    publiee_le DATETIME NULL,
    cree_le TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    CONSTRAINT fk_annonce_gestionnaire FOREIGN KEY (gestionnaire_id)
        REFERENCES gestionnaire (id) ON DELETE RESTRICT,
    CONSTRAINT chk_annonce_publiee CHECK (publiee IN (0, 1))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS visiteur (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    etudiant_id BIGINT UNSIGNED NOT NULL,
    nom_visiteur VARCHAR(200) NOT NULL,
    motif VARCHAR(500) NULL,
    entree_le DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    sortie_le DATETIME NULL,
    PRIMARY KEY (id),
    CONSTRAINT fk_visiteur_etudiant FOREIGN KEY (etudiant_id)
        REFERENCES etudiant (id) ON DELETE RESTRICT,
    CONSTRAINT chk_visiteur_horaires CHECK (sortie_le IS NULL OR sortie_le >= entree_le)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS journal_activite (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    utilisateur_id BIGINT UNSIGNED NULL,
    action VARCHAR(200) NOT NULL,
    entite VARCHAR(100) NULL,
    entite_id BIGINT UNSIGNED NULL,
    details TEXT NULL,
    cree_le TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_journal_utilisateur_date (utilisateur_id, cree_le),
    CONSTRAINT fk_journal_utilisateur FOREIGN KEY (utilisateur_id)
        REFERENCES utilisateur (id) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS historique_occupation (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    chambre_id BIGINT UNSIGNED NOT NULL,
    etudiant_id BIGINT UNSIGNED NOT NULL,
    reservation_id BIGINT UNSIGNED NULL,
    debut DATE NOT NULL,
    fin DATE NULL,
    PRIMARY KEY (id),
    CONSTRAINT fk_historique_chambre FOREIGN KEY (chambre_id)
        REFERENCES chambre (id) ON DELETE RESTRICT,
    CONSTRAINT fk_historique_etudiant FOREIGN KEY (etudiant_id)
        REFERENCES etudiant (id) ON DELETE RESTRICT,
    CONSTRAINT fk_historique_reservation FOREIGN KEY (reservation_id)
        REFERENCES reservation (id) ON DELETE SET NULL,
    CONSTRAINT chk_historique_dates CHECK (fin IS NULL OR debut <= fin)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

DROP TRIGGER IF EXISTS trg_reservation_insert;
DROP TRIGGER IF EXISTS trg_reservation_update;
DROP TRIGGER IF EXISTS trg_reservation_delete;
DROP TRIGGER IF EXISTS trg_chambre_protegee_suppression;

DELIMITER $$
CREATE TRIGGER trg_reservation_insert
BEFORE INSERT ON reservation
FOR EACH ROW
BEGIN
    IF NEW.statut IN ('EN_ATTENTE', 'CONFIRMEE') AND
       EXISTS (SELECT 1 FROM reservation r
               WHERE r.chambre_id = NEW.chambre_id
                 AND r.statut IN ('EN_ATTENTE', 'CONFIRMEE')
                 AND NEW.date_debut < r.date_fin AND NEW.date_fin > r.date_debut) THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Cette chambre est déjà réservée sur cette période';
    END IF;
    IF NEW.occupants > (SELECT capacite FROM chambre WHERE id = NEW.chambre_id) THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'La capacité de la chambre est dépassée';
    END IF;
    IF NEW.statut IN ('EN_ATTENTE', 'CONFIRMEE') AND
       (SELECT statut FROM chambre WHERE id = NEW.chambre_id) = 'MAINTENANCE' THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Cette chambre est en maintenance';
    END IF;
END$$

CREATE TRIGGER trg_reservation_update
BEFORE UPDATE ON reservation
FOR EACH ROW
BEGIN
    IF NEW.statut IN ('EN_ATTENTE', 'CONFIRMEE') AND
       EXISTS (SELECT 1 FROM reservation r
               WHERE r.chambre_id = NEW.chambre_id AND r.id <> OLD.id
                 AND r.statut IN ('EN_ATTENTE', 'CONFIRMEE')
                 AND NEW.date_debut < r.date_fin AND NEW.date_fin > r.date_debut) THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Cette chambre est déjà réservée sur cette période';
    END IF;
    IF NEW.occupants > (SELECT capacite FROM chambre WHERE id = NEW.chambre_id) THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'La capacité de la chambre est dépassée';
    END IF;
    IF NEW.statut IN ('EN_ATTENTE', 'CONFIRMEE') AND
       (SELECT statut FROM chambre WHERE id = NEW.chambre_id) = 'MAINTENANCE' THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Cette chambre est en maintenance';
    END IF;
END$$

CREATE TRIGGER trg_reservation_delete
AFTER DELETE ON reservation
FOR EACH ROW
BEGIN
    UPDATE chambre
    SET statut = CASE
        WHEN statut = 'MAINTENANCE' THEN statut
        WHEN EXISTS (SELECT 1 FROM reservation r
                     WHERE r.chambre_id = OLD.chambre_id AND r.statut = 'CONFIRMEE'
                       AND CURDATE() >= r.date_debut AND CURDATE() < r.date_fin)
            THEN 'OCCUPEE'
        ELSE 'LIBRE'
    END
    WHERE id = OLD.chambre_id;
END$$

CREATE TRIGGER trg_chambre_protegee_suppression
BEFORE DELETE ON chambre
FOR EACH ROW
BEGIN
    IF EXISTS (SELECT 1 FROM reservation r
               WHERE r.chambre_id = OLD.id AND r.statut IN ('EN_ATTENTE', 'CONFIRMEE')) THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Impossible de supprimer une chambre avec une réservation active';
    END IF;
END$$
DELIMITER ;

DROP TRIGGER IF EXISTS trg_reservation_after_insert;
DROP TRIGGER IF EXISTS trg_reservation_after_update;
DELIMITER $$
CREATE TRIGGER trg_reservation_after_insert
AFTER INSERT ON reservation
FOR EACH ROW
BEGIN
    UPDATE chambre
    SET statut = CASE
        WHEN statut = 'MAINTENANCE' THEN statut
        WHEN EXISTS (SELECT 1 FROM reservation r
                     WHERE r.chambre_id = NEW.chambre_id AND r.statut = 'CONFIRMEE'
                       AND CURDATE() >= r.date_debut AND CURDATE() < r.date_fin)
            THEN 'OCCUPEE'
        ELSE 'LIBRE'
    END
    WHERE id = NEW.chambre_id;
END$$

CREATE TRIGGER trg_reservation_after_update
AFTER UPDATE ON reservation
FOR EACH ROW
BEGIN
    UPDATE chambre
    SET statut = CASE
        WHEN statut = 'MAINTENANCE' THEN statut
        WHEN EXISTS (SELECT 1 FROM reservation r
                     WHERE r.chambre_id = OLD.chambre_id AND r.statut = 'CONFIRMEE'
                       AND CURDATE() >= r.date_debut AND CURDATE() < r.date_fin)
            THEN 'OCCUPEE'
        ELSE 'LIBRE'
    END
    WHERE id = OLD.chambre_id;
    UPDATE chambre
    SET statut = CASE
        WHEN statut = 'MAINTENANCE' THEN statut
        WHEN EXISTS (SELECT 1 FROM reservation r
                     WHERE r.chambre_id = NEW.chambre_id AND r.statut = 'CONFIRMEE'
                       AND CURDATE() >= r.date_debut AND CURDATE() < r.date_fin)
            THEN 'OCCUPEE'
        ELSE 'LIBRE'
    END
    WHERE id = NEW.chambre_id;
END$$
DELIMITER ;

INSERT IGNORE INTO utilisateur (id, email, mot_de_passe_hash, role, statut_approbation)
VALUES (1, 'gestionnaire@home-student.fr',
        '$2a$10$FEptaoZkqVNFmUp0JhZswOg1blgOiXI0Yi2RaJ1bx8kDlxUMYrF42',
        'GESTIONNAIRE', 'APPROUVE');
INSERT IGNORE INTO utilisateur (id, email, mot_de_passe_hash, role, statut_approbation)
VALUES (2, 'etudiant@home-student.fr',
        '$2a$10$FEptaoZkqVNFmUp0JhZswOg1blgOiXI0Yi2RaJ1bx8kDlxUMYrF42',
        'ETUDIANT', 'APPROUVE');
INSERT IGNORE INTO gestionnaire (id, utilisateur_id, prenom, nom)
VALUES (1, 1, 'Camille', 'Gestionnaire');
INSERT IGNORE INTO etudiant (id, utilisateur_id, numero_etudiant, prenom, nom)
VALUES (1, 2, 'DEMO-2026', 'Alex', 'Étudiant');

INSERT IGNORE INTO batiment (id, nom, adresse, nombre_etages)
VALUES (1, 'Résidence des Érables', '12 rue des Écoles', 4);
INSERT IGNORE INTO equipement (id, nom, description)
VALUES (1, 'Bureau', 'Bureau de travail'),
       (2, 'Wi-Fi', 'Accès internet sans fil'),
       (3, 'Réfrigérateur', 'Réfrigérateur individuel');
INSERT IGNORE INTO chambre (id, batiment_id, numero, etage, type_chambre, capacite, prix_mensuel, statut, description)
VALUES (1, 1, '101', 1, 'SIMPLE', 1, 450, 'LIBRE', 'Chambre individuelle lumineuse'),
       (2, 1, '102', 1, 'DOUBLE', 2, 320, 'LIBRE', 'Chambre double avec espace commun'),
       (3, 1, '201', 2, 'STUDIO', 1, 590, 'LIBRE', 'Studio avec kitchenette');
INSERT IGNORE INTO chambre_equipement (chambre_id, equipement_id, quantite)
VALUES (1, 1, 1), (1, 2, 1), (2, 1, 2), (2, 2, 1), (3, 1, 1), (3, 2, 1), (3, 3, 1);
INSERT INTO reservation (id, etudiant_id, chambre_id, date_debut, date_fin, occupants, statut)
SELECT 1, 1, 1, DATE_SUB(CURDATE(), INTERVAL 20 DAY),
       DATE_ADD(CURDATE(), INTERVAL 180 DAY), 1, 'CONFIRMEE'
WHERE NOT EXISTS (SELECT 1 FROM reservation WHERE id = 1);
INSERT IGNORE INTO technicien (id, prenom, nom, specialite)
VALUES (1, 'Samir', 'Technicien', 'Plomberie');
INSERT IGNORE INTO incident (id, etudiant_id, chambre_id, categorie, description, priorite, statut)
VALUES (1, 1, 1, 'INTERNET', 'Exemple de signalement de démonstration', 'NORMALE', 'NOUVEAU');
INSERT IGNORE INTO paiement (id, etudiant_id, reservation_id, periode, montant_attendu,
                             montant_paye, date_echeance, statut)
VALUES (1, 1, 1, DATE_FORMAT(CURDATE(), '%Y-%m'), 450, 0,
        DATE_ADD(CURDATE(), INTERVAL 10 DAY), 'EN_ATTENTE');
INSERT IGNORE INTO annonce (id, gestionnaire_id, titre, contenu, publiee, publiee_le)
VALUES (1, 1, 'Bienvenue', 'Bienvenue dans la résidence des Érables.', 1, CURRENT_TIMESTAMP);
