# Contributing

[Español](CONTRIBUTING.md) · **English**

Thanks for your interest! This is a small learning project, and every contribution helps.

## Useful contributions

- **Test on another 9670** or another OS 6 version and report the result. Include the `C9670` lines from `scripts/install.sh eventlog`.
- **App improvements** that use only public APIs.
- **Research** into a **signature free** path to the live viewfinder or external display.
- **Documentation** corrections, missing steps, and translations.

## Rules

1. **Do not commit RIM software**: no SDK, system `.cod` files, or JDE jars. `.gitignore` already excludes them.
2. **Do not use signed APIs**: if `scripts/build.sh` produces a `.csl`, the change will not work on a physical phone.
3. **Use Java ME (CLDC 1.1)**: no generics, autoboxing, or `for-each` loops. See the [development guide](docs/DEVELOPMENT_GUIDE.en.md).
4. **Do not post complete phone logs**: they can contain the PIN, contacts, or networks. Share only the app's lines.
5. **Test on a physical phone** if possible, and state in the PR whether you did.

## Workflow

1. Fork the repository and create a branch: `git checkout -b improvement/short-description`.
2. Build with `scripts/build.sh`.
3. Open a pull request explaining what changed, why, and how you tested it.

Use the issue templates to report problems.
