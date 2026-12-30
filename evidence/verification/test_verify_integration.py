"""Negative checks against the current integration gate without editing the source tree."""
from pathlib import Path
import runpy
from unittest.mock import patch
import unittest

inspect = runpy.run_path(str(Path(__file__).with_name("verify-integration.py")))["inspect"]


class IntegrationContractTest(unittest.TestCase):
    workspace = Path(__file__).resolve().parent.parent

    def inspect_with_gradle_change(self, old, new):
        original = Path.read_text
        target = self.workspace / "acceptance/eta-source-tree/app/build.gradle.kts"

        def altered(path, *args, **kwargs):
            text = original(path, *args, **kwargs)
            if path == target:
                if old not in text:
                    raise AssertionError("Mutation no longer matches the real build configuration")
                return text.replace(old, new, 1)
            return text

        with patch.object(Path, "read_text", altered):
            return inspect(self.workspace)

    def test_rejects_yang_min_sdk_regression(self):
        result = self.inspect_with_gradle_change("minSdk = 27", "minSdk = 33")
        self.assertFalse(result["passed"])
        self.assertIn("Target minSdk must remain 27", result["errors"])

    def test_rejects_nexo_identity_overlay(self):
        result = self.inspect_with_gradle_change('applicationId = "io.github.mangi.eta"',
                                                'applicationId = "io.github.zhh_lgtm.nexo"')
        self.assertFalse(result["passed"])
        self.assertIn('Target applicationId must remain "io.github.mangi.eta"', result["errors"])

    def test_rejects_undefined_yang_icon_alias(self):
        result = self.inspect_with_gradle_change("implementation(libs.miuix.ui)",
                                                "implementation(libs.miuix.ui)\n    implementation(libs.miuix.icons)")
        self.assertFalse(result["passed"])
        self.assertIn("libs.miuix.icons is referenced but missing from the target version catalog", result["errors"])

    def test_inventory_distinguishes_selected_ports_from_full_patch_application(self):
        result = inspect(self.workspace)
        self.assertTrue(result["passed"])
        self.assertFalse(result["yangLayersApplied"])
        self.assertFalse(result["allYangFeaturesPorted"])
        self.assertEqual(
            [3, 4, 5, 6, 8, 9, 17, 19, 22, 23, 26, 27, 28, 29, 30],
            [item["layer"] for item in result["selectedYangBehaviorPorts"]],
        )


if __name__ == "__main__":
    unittest.main()
