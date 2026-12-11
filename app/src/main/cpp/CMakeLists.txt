cmake_minimum_required(VERSION 3.22.1)
project(fkinject C)

# Build a real PIE executable, but name it lib*.so so Android's packaging
# pipeline extracts it into nativeLibraryDir with execute permission. This is
# the same pattern Anland uses for its root helpers. It is launched through the
# user's configured su command.
add_executable(fkinject fkinject.c)
set_target_properties(fkinject PROPERTIES
    PREFIX "lib"
    OUTPUT_NAME "fkinject"
    SUFFIX ".so"
)
target_compile_options(fkinject PRIVATE -Wall -Wextra -O2)
