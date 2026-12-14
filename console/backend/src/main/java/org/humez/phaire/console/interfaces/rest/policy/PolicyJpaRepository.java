package org.humez.phaire.console.interfaces.rest.policy;

import org.springframework.data.jpa.repository.JpaRepository;

interface PolicyJpaRepository extends JpaRepository<PolicyEntity, String> {}
