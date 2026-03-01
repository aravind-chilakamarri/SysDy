# Push this project to your GitHub

The project is already committed locally. Follow these steps to put it in a **new** repository under [github.com/aravind-chilakamarri](https://github.com/aravind-chilakamarri).

## 1. Create a new repository on GitHub

1. Go to **https://github.com/new**
2. Sign in as **aravind-chilakamarri**
3. Set **Repository name** (e.g. `SysDy` or `system-design-daily`)
4. Choose **Public**
5. **Do not** add a README, .gitignore, or license (this repo already has them)
6. Click **Create repository**

## 2. Add remote and push

In your project folder (e.g. `Desktop/SysDy`), run (replace `REPO_NAME` with the name you chose):

```bash
cd /Users/aravindchilakamarri/Desktop/SysDy

# Add your new repo as remote (use your actual repo name)
git remote add origin https://github.com/aravind-chilakamarri/REPO_NAME.git

# Push the main branch
git push -u origin main
```

**Example** if the repo name is `SysDy`:

```bash
git remote add origin https://github.com/aravind-chilakamarri/SysDy.git
git push -u origin main
```

If GitHub created a default branch named `master`, use:

```bash
git push -u origin main:main
```

or rename your local branch and push:

```bash
git branch -M main
git push -u origin main
```

## 3. Verify

Open `https://github.com/aravind-chilakamarri/REPO_NAME` and confirm the README, backend, frontend, and docs are there.

## Using GitHub CLI (optional)

If you have [GitHub CLI](https://cli.github.com/) installed and authenticated:

```bash
cd /Users/aravindchilakamarri/Desktop/SysDy
gh repo create SysDy --public --source=. --remote=origin --push
```

This creates the repo and pushes in one step.
