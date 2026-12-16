// The preview Worker. Cloudflare Workers Builds deploys this file on every push with no build
// step at all (nothing to compile, no JDK, no npm scripts), so builds work independently on
// every branch and pull request and agents always get a preview URL.
//
// It serves two things:
//
// - The committed landing page from ./site, for /about. Until GitHub Pages has the game, the
//   root shows the same page.
// - Everything else is the game itself, proxied from the GitHub Pages deployment that
//   .github/workflows/pages.yml builds and deploys on every push to main. The game's release
//   module is about 66 MB, past Workers' 25 MiB per-file asset limit, so the Worker cannot host
//   the game's files directly; proxying keeps this deploy a seconds-long, zero-build job that
//   still serves the full game. docs/self-hosting.md: the game's page uses relative URLs only,
//   so it plays from this Worker's root exactly as it plays from Pages' sub-path.
//
// The game's browser build is compiled by TeaVM from Java with a 20 GB heap (AGENTS.md), which
// no Cloudflare build machine offers; that compile lives on GitHub Actions, never here.
const PAGES_ORIGIN = "https://skibidi-math.github.io";
const PAGES_BASE = "/eagler-meteor";

// Paths served from the committed ./site folder instead of the proxied game.
const LANDING_PATHS = new Set(["/about", "/about/"]);

export default {
  async fetch(request, env) {
    const url = new URL(request.url);

    if (LANDING_PATHS.has(url.pathname)) {
      return env.ASSETS.fetch(request);
    }

    // Everything else is the game, proxied from GitHub Pages' project sub-path to this root.
    let upstream;
    try {
      upstream = await fetch(
        new URL(PAGES_BASE + url.pathname + url.search, PAGES_ORIGIN),
        { headers: { "user-agent": "eagler-meteor preview worker" } },
      );
    } catch {
      return serveLanding(env, url);
    }
    if (url.pathname === "/" && upstream.status >= 400) {
      // Pages has no deployment yet: the landing page explains that instead of a 404.
      return serveLanding(env, url);
    }
    return upstream;
  },
};

function serveLanding(env, url) {
  return env.ASSETS.fetch(new Request(new URL("/", url.origin)));
}
