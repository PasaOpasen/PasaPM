ROOT := $(abspath $(dir $(lastword $(MAKEFILE_LIST))))
JAVA17 := $(firstword $(wildcard /usr/lib/jvm/java-17-temurin-jdk /usr/lib/jvm/temurin-17-jdk /usr/lib/jvm/java-17-openjdk))
ifneq ($(JAVA17),)
export JAVA_HOME := $(JAVA17)
export PATH := $(JAVA_HOME)/bin:$(PATH)
endif

ifneq ($(findstring /tmp/cursor-sandbox-cache,$(GRADLE_USER_HOME)),)
override GRADLE_USER_HOME := $(HOME)/.gradle
endif
ifeq ($(GRADLE_USER_HOME),)
override GRADLE_USER_HOME := $(HOME)/.gradle
endif
export GRADLE_USER_HOME

ifeq ($(TMPDIR),)
TMPDIR := $(HOME)/.cache/pasa-tmp
endif
export TMPDIR
$(shell mkdir -p "$(TMPDIR)")

ANDROID_HOME ?= $(HOME)/Android/Sdk
export ANDROID_HOME
GRADLE := $(ROOT)/gradlew
DEBUG_APK := $(ROOT)/app/build/outputs/apk/debug/PasaPM.apk

.PHONY: help debug test check install-debug clean

help:
	@echo "Pasa PM"
	@echo "  make debug         собрать debug APK"
	@echo "  make test          модульные тесты"
	@echo "  make check         тесты и debug-сборка"
	@echo "  make install-debug поставить debug APK по кабелю"

debug:
	$(GRADLE) assembleDebug
	@echo "Готово: $(DEBUG_APK)"

test:
	$(GRADLE) testDebugUnitTest

check:
	$(GRADLE) testDebugUnitTest assembleDebug

install-debug: debug
	adb install -r "$(DEBUG_APK)"

clean:
	$(GRADLE) clean
