"""Conservative, configurable-by-code pedestrian access policy.

Unknown permissions are NOT proof of access. In this baseline, only listed
road classes are inferred accessible; major roads need explicit foot permission.
OSM motor-vehicle oneway is intentionally not used as pedestrian direction.
"""

DEFAULT_ALLOWED = frozenset({
    'footway', 'pedestrian', 'path', 'living_street', 'residential',
    'tertiary', 'tertiary_link', 'unclassified', 'service',
})
EXPLICIT_FOOT_ALLOWED = frozenset({'yes', 'designated', 'permissive', 'official'})
EXPLICIT_FOOT_DENIED = frozenset({'no', 'private', 'use_sidepath'})
RESTRICTED_ACCESS = frozenset({'no', 'private', 'customers', 'delivery', 'destination', 'agricultural', 'forestry'})
ALWAYS_EXCLUDED = frozenset({'motorway', 'motorway_link', 'construction', 'proposed', 'raceway'})


def normalize(value):
    if value is None:
        return None
    value = str(value).strip().lower()
    return value or None


def is_running_accessible(highway, foot=None, access=None, sidewalk=None):
    """Whether an edge is eligible under the conservative running policy.

    sidewalk is retained for future route-quality scoring, NOT used as a legal
    access override. Explicit foot permission overrides generic access tags;
    explicit foot prohibition takes precedence over generic access permission.
    """
    highway, foot, access = map(normalize, (highway, foot, access))
    if highway is None or highway in ALWAYS_EXCLUDED:
        return False
    if foot in EXPLICIT_FOOT_DENIED:
        return False
    if foot in EXPLICIT_FOOT_ALLOWED:
        return True
    # Unknown explicit foot tags are not treated as permission.
    if foot is not None:
        return False
    if access in RESTRICTED_ACCESS:
        return False
    # Unknown access restrictions are not assumed to grant public access.
    if access not in (None, 'yes', 'permissive', 'designated'):
        return False
    return highway in DEFAULT_ALLOWED
