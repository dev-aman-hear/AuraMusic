cmake_minimum_required(VERSION 3.22.1)
project(aura_pcm C)
add_library(aura_pcm SHARED aura_pcm.c)
target_link_libraries(aura_pcm dl)
