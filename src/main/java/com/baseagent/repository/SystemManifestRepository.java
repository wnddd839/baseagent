package com.baseagent.repository;

import com.baseagent.model.SystemManifestEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface SystemManifestRepository extends JpaRepository<SystemManifestEntity, String> {
}
