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

import eu.occtet.bocfrontend.BocFrontendApplication;
import eu.occtet.bocfrontend.entity.Organization;
import eu.occtet.bocfrontend.entity.SafetyContext;
import eu.occtet.bocfrontend.entity.SoftwareComponent;
import eu.occtet.bocfrontend.view.softwareComponent.SoftwareComponentDetailView;
import io.jmix.core.DataManager;
import io.jmix.flowui.DialogWindows;
import io.jmix.flowui.component.textfield.TypedTextField;
import io.jmix.flowui.component.upload.FileUploadField;
import io.jmix.flowui.kit.component.button.JmixButton;
import io.jmix.flowui.model.CollectionContainer;
import io.jmix.flowui.testassist.FlowuiTestAssistConfiguration;
import io.jmix.flowui.testassist.UiTest;
import io.jmix.flowui.testassist.UiTestUtils;
import io.jmix.flowui.view.ViewControllerUtils;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@UiTest
@SpringBootTest(classes = {BocFrontendApplication.class, FlowuiTestAssistConfiguration.class})
class SafetyContextImportUiTest {
    @Autowired DataManager dataManager;
    @Autowired DialogWindows dialogWindows;
    private SoftwareComponent component;
    private Organization organization;

    @Test
    void importsFileRefreshesGridAndRejectsInvalidOrMismatchedFiles() {
        organization = dataManager.create(Organization.class);
        organization.setOrganizationName("safety-import-" + UUID.randomUUID());
        organization = dataManager.save(organization);
        component = dataManager.create(SoftwareComponent.class);
        component.setName("safety-import-" + UUID.randomUUID());
        component.setVersion("1");
        component.setPurl("pkg:generic/safety-import@1");
        component.setOrganization(organization);
        component = dataManager.save(component);

        var window = dialogWindows.detail(UiTestUtils.getCurrentView(), SoftwareComponent.class)
                .withViewClass(SoftwareComponentDetailView.class).editEntity(component).build();
        window.open();
        try {
            var view = window.getView();
            FileUploadField upload = UiTestUtils.getComponent(view, "safetyContextFile");
            JmixButton importButton = UiTestUtils.getComponent(view, "importSafetyContext");
            CollectionContainer<SafetyContext> contexts = ViewControllerUtils.getViewData(view).getContainer("safetyContextsDc");
            assertTrue(importButton.isEnabled());
            assertTrue(contexts.getItems().isEmpty());

            upload.setValue(payload(component.getPurl()));
            importButton.click();
            assertEquals(1, contexts.getItems().size());
            assertEquals(Boolean.FALSE, contexts.getItems().getFirst().getSafetyRelevant());
            assertEquals("Owner review", contexts.getItems().getFirst().getRationale());
            assertNull(upload.getValue());

            upload.setValue("{".getBytes(StandardCharsets.UTF_8));
            importButton.click();
            upload.setValue(payload("pkg:generic/different@1"));
            importButton.click();
            assertEquals(1, contexts.getItems().size());

            TypedTextField<String> name = UiTestUtils.getComponent(view, "nameField");
            name.setValue("unsaved-change");
            upload.setValue(payload(component.getPurl()));
            importButton.click();
            assertEquals(1, dataManager.load(SafetyContext.class)
                    .query("e.softwareComponent.id = ?1", component.getId()).list().size());
        } finally {
            window.getView().closeWithDiscard();
        }
        var reopened = dialogWindows.detail(UiTestUtils.getCurrentView(), SoftwareComponent.class)
                .withViewClass(SoftwareComponentDetailView.class).editEntity(component).build();
        reopened.open();
        try {
            CollectionContainer<SafetyContext> contexts = ViewControllerUtils.getViewData(reopened.getView()).getContainer("safetyContextsDc");
            assertEquals(1, contexts.getItems().size());
        } finally {
            reopened.getView().closeWithDiscard();
        }
    }

    private byte[] payload(String purl) {
        return ("{\"purl\":\"" + purl + "\",\"safetyRelevant\":false,\"rationale\":\"Owner review\"}")
                .getBytes(StandardCharsets.UTF_8);
    }

    @AfterEach
    void cleanUp() {
        if (component != null && component.getId() != null) {
            dataManager.load(SafetyContext.class).query("e.softwareComponent.id = ?1", component.getId())
                    .list().forEach(dataManager::remove);
            dataManager.remove(component);
        }
        if (organization != null) dataManager.remove(organization);
    }
}
