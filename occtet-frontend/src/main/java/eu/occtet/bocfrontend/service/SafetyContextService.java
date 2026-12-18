/*
 * Copyright (C) 2025 Bitsea GmbH
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     https:www.apache.orglicensesLICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 *
 * SPDX-License-Identifier: Apache-2.0
 * License-Filename: LICENSE
 */


package eu.occtet.bocfrontend.service;

import eu.occtet.bocfrontend.dao.SafetyContextRepository;
import eu.occtet.bocfrontend.dao.SoftwareComponentRepository;
import eu.occtet.bocfrontend.entity.SafetyContext;
import eu.occtet.bocfrontend.entity.SoftwareComponent;
import io.jmix.core.DataManager;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.List;
import java.util.NoSuchElementException;

/** Persists individual assessments using the caller's Jmix access constraints. */
@Service
public class SafetyContextService {
    private final SafetyContextRepository contexts;
    private final SoftwareComponentRepository components;
    private final DataManager dataManager;

    public SafetyContextService(SafetyContextRepository contexts,
                                SoftwareComponentRepository components, DataManager dataManager) {
        this.contexts = contexts;
        this.components = components;
        this.dataManager = dataManager;
    }

    public List<SafetyContext> findByPurl(String purl) {
        return contexts.findByPurl(requiredPurl(purl));
    }

    @Transactional
    public SafetyContext createSafetyContext(SafetyContextInput input) {
        SoftwareComponent component = resolveComponent(input);
        SafetyContext context = dataManager.create(SafetyContext.class);
        apply(context, component, input);
        return contexts.save(context);
    }

    /** Imports into the explicitly selected, accessible component, never another PURL match. */
    @Transactional
    public SafetyContext createSafetyContext(SafetyContextInput input, Long componentId) {
        validateInput(input);
        if (componentId == null) throw new IllegalArgumentException("Select a saved component before importing");
        SoftwareComponent component = components.findById(componentId)
                .orElseThrow(() -> new NoSuchElementException("Selected component not found or not accessible"));
        if (!requiredPurl(input.purl()).equals(component.getPurl())) {
            throw new IllegalArgumentException("The JSON PURL does not match the selected component");
        }
        SafetyContext context = dataManager.create(SafetyContext.class);
        apply(context, component, input);
        return contexts.save(context);
    }

    @Transactional
    public SafetyContext updateSafetyContext(Long id, SafetyContextInput input) {
        if (id == null) throw new IllegalArgumentException("Safety context ID is required");
        SoftwareComponent component = resolveComponent(input);
        SafetyContext context = contexts.findById(id)
                .orElseThrow(() -> new NoSuchElementException("Safety context not found"));
        apply(context, component, input);
        return contexts.save(context);
    }

    private SoftwareComponent resolveComponent(SafetyContextInput input) {
        validateInput(input);
        String purl = requiredPurl(input.purl());
        List<SoftwareComponent> matches = components.findByPurl(purl);
        if (matches.isEmpty()) throw new NoSuchElementException("Component not found");
        if (matches.size() != 1)
            throw new IllegalArgumentException("PURL matches multiple components");
        return matches.get(0);
    }

    private static void validateInput(SafetyContextInput input) {
        if (input == null || input.safetyRelevant() == null)
            throw new IllegalArgumentException("Input and safetyRelevant are required");
        requiredPurl(input.purl());
        checkLength(input.safetyCategory(), "safetyCategory");
        checkLength(input.assuranceLevel(), "assuranceLevel");
        checkLength(input.source(), "source");
    }

    private static String requiredPurl(String purl) {
        if (purl == null || purl.isBlank()) throw new IllegalArgumentException("PURL is required");
        return purl.trim();
    }

    private static void checkLength(String value, String field) {
        if (value != null && value.length() > 255)
            throw new IllegalArgumentException(field + " must not exceed 255 characters");
    }

    private static void apply(SafetyContext context, SoftwareComponent component, SafetyContextInput input) {
        context.setSoftwareComponent(component);
        context.setSafetyRelevant(input.safetyRelevant());
        context.setSafetyCategory(input.safetyCategory());
        context.setAssuranceLevel(input.assuranceLevel());
        context.setRationale(input.rationale());
        context.setSource(input.source());
        context.setSourceDocument(input.sourceDocument());
    }
}
