"""Expose PlatformIO's Windows compiler without changing the system PATH."""
from os.path import join

Import("env")

toolchain_dir = env.PioPlatform().get_package_dir("toolchain-gccmingw32")
env.PrependENVPath("PATH", join(toolchain_dir, "bin"))
# The test runner starts outside SCons' PATH; avoid compiler runtime DLLs.
env.Append(LINKFLAGS=["-static", "-static-libgcc", "-static-libstdc++"])
