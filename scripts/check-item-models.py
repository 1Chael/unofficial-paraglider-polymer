#!/usr/bin/env python3
"""Check the item model definitions used by the overlay against the local base jar."""
import json
from pathlib import Path
from zipfile import ZipFile

root = Path(__file__).resolve().parents[1]
base = root / "libs/Paraglider-fabric-26.2-26.2.1+fabric.jar"
resources = root / "src/main/resources"
gliders = {"paraglider", "deku_leaf"}
errors = []


def check_model(value, archive, name):
    if isinstance(value, dict):
        if value.get("property", "").startswith("paraglider:"):
            errors.append(f"{name}: custom client property")
        model = value.get("model")
        if isinstance(model, str):
            namespace, path = model.split(":", 1)
            target = f"assets/{namespace}/models/{path}.json"
            if namespace == "paraglider" and target not in archive.namelist():
                errors.append(f"{name}: missing {target}")
            if namespace == "paraglider_polymer":
                local = resources / target
                if not local.is_file():
                    errors.append(f"{name}: missing {target}")
                else:
                    check_model(json.loads(local.read_text()), archive, name)
        for child in value.values():
            check_model(child, archive, name)
    elif isinstance(value, list):
        for child in value:
            check_model(child, archive, name)


with ZipFile(base) as archive:
    prefix = "assets/paraglider/items/"
    names = [n for n in archive.namelist() if n.startswith(prefix) and n.endswith(".json")]
    if not names:
        errors.append("No base item definitions found")
    for glider in gliders:
        opened = resources / f"assets/paraglider_polymer/items/{glider}_open.json"
        if not opened.is_file():
            errors.append(f"{glider}: missing deployed definition")
        else:
            data = json.loads(opened.read_text())
            check_model(data, archive, glider + "_open")
            wrapper = resources / f"assets/paraglider_polymer/models/item/{glider}_deployed.json"
            if wrapper.is_file():
                model = json.loads(wrapper.read_text())
                check_model({"model": model.get("parent")}, archive, glider + "_deployed")
                for hand in ("thirdperson_righthand", "thirdperson_lefthand"):
                    if model.get("display", {}).get(hand, {}).get("scale") != [0, 0, 0]:
                        errors.append(f"{glider}: visible deployed hand model")
            else:
                errors.append(f"{glider}: missing deployed model")
        canopy = resources / f"assets/paraglider_polymer/items/{glider}_canopy.json"
        if canopy.is_file():
            data = json.loads(canopy.read_text())
            if data.get("model", {}).get("model") != f"paraglider:item/{glider}_on":
                errors.append(f"{glider}: canopy must use the original model")
            check_model(data, archive, glider + "_canopy")
        else:
            errors.append(f"{glider}: missing canopy definition")
    for name in names:
        item = name.removeprefix(prefix).removesuffix(".json")
        if item in gliders:
            definition = resources / f"assets/paraglider_polymer/items/{item}.json"
            if not definition.is_file():
                errors.append(f"{item}: missing replacement definition")
                continue
            data = json.loads(definition.read_text())
        else:
            data = json.loads(archive.read(name))
        check_model(data, archive, item)
if errors:
    raise SystemExit("\n".join(errors))
print(f"Checked {len(names)} item definitions")
