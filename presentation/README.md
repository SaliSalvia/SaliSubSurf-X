# SaliSurf-X interactive presentation

This static presentation was consolidated from the former
`SaliSalvia/salisurf-x-presentation` repository into the canonical
`SaliSalvia/SaliSubSurf-X` repository.

Open `index.html` locally, or publish the `presentation/` directory using
`.github/workflows/presentation-pages.yml`.

**One-time GitHub setup:** open **Settings → Pages → Build and deployment → Source** and
select **GitHub Actions**. The workflow checks whether Pages is enabled. Until the owner
completes that setup, it skips the deployment with a notice instead of attempting a
privileged repository-setting change. Subsequent pushes to `main` that touch
`presentation/**` deploy the site automatically.

The source of the imported site is recorded in [SOURCE.md](SOURCE.md).
