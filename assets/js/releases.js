
(() => {
  "use strict";

  const API = "https://api.github.com/repos/SiddharthC0/siddys-simple-plugin/releases";
  const RELEASES_URL = "https://github.com/SiddharthC0/siddys-simple-plugin/releases";

  const MINECRAFT_VERSIONS = [
    "1.21.8", "1.21.9", "1.21.10", "1.21.11",
    "26.0", "26.1", "26.1.2", "26.2", "26.3"
  ];

  const list = document.getElementById("release-list");
  const search = document.getElementById("release-search");
  const sort = document.getElementById("sort-releases");
  const versionFilter = document.getElementById("filter-version");
  const minecraftFilter = document.getElementById("filter-minecraft");
  const loaderFilter = document.getElementById("filter-loader");
  const count = document.getElementById("release-count");
  const resultsLabel = document.getElementById("results-label");
  const empty = document.getElementById("release-empty");


  let currentPage = 1;
  let hasMore = true;
  let isLoading = false;
  const PAGE_SIZE = 3;

  const loadMoreButton = document.createElement("button");
  loadMoreButton.type = "button";
  loadMoreButton.className = "show-more-releases";
  loadMoreButton.textContent = "Show more releases ↓";
  loadMoreButton.hidden = true;

  list.insertAdjacentElement("afterend", loadMoreButton);

  let releases = [];

  function compareVersions(a, b) {
    const first = a.split(".").map(Number);
    const second = b.split(".").map(Number);

    for (let i = 0; i < Math.max(first.length, second.length); i++) {
      const difference = (first[i] || 0) - (second[i] || 0);
      if (difference !== 0) return difference;
    }

    return 0;
  }

  function escapeHTML(value) {
    return String(value ?? "").replace(/[&<>"']/g, char => ({
      "&": "&amp;",
      "<": "&lt;",
      ">": "&gt;",
      '"': "&quot;",
      "'": "&#39;"
    })[char]);
  }

  function formatDate(date) {
    return new Intl.DateTimeFormat("en-IN", {
      day: "numeric",
      month: "long",
      year: "numeric"
    }).format(new Date(date));
  }

  function getMinecraftCompatibility(release) {
    const body = release.body || "";
    const match = body.match(
      /(?:minecraft(?:\s+versions?)?|mc)\s*:\s*([^\r\n]+)/i
    );

    if (!match) {
      if (release.tag_name.replace(/^v/i, "") === "7.0.0") {
        return { minimums: ["1.21.8"], exact: [] };
      }

      return { minimums: [], exact: [] };
    }

    const values = match[1].match(/\d+(?:\.\d+)+\+?/g) || [];

    return {
      minimums: values
        .filter(value => value.endsWith("+"))
        .map(value => value.slice(0, -1)),
      exact: values.filter(value => !value.endsWith("+"))
    };
  }

  function supportsMinecraft(release, selectedVersion) {
    if (selectedVersion === "all") return true;

    const compatibility = release.minecraft;

    return compatibility.exact.includes(selectedVersion) ||
      compatibility.minimums.some(minimum =>
        compareVersions(selectedVersion, minimum) >= 0
      );
  }

  function getLoaders(release) {
    const match = (release.body || "").match(
      /(?:loaders?|platforms?)\s*:\s*([^\r\n]+)/i
    );

    if (!match) return [];

    return match[1]
      .split(/[,|]/)
      .map(value => value.trim())
      .filter(Boolean);
  }

  function getFeatures(body) {
    if (!body) return ["No release description provided."];

    return body
      .split(/\r?\n/)
      .map(line => line.trim())
      .filter(line =>
        /^[-*+]\s+/.test(line) &&
        !/^(minecraft|mc|loaders?|platforms?)\s*:/i.test(line)
      )
      .map(line => line.replace(/^[-*+]\s+/, ""))
      .slice(0, 30);
  }

  function addOptions(select, values) {
    const existing = new Set(
      [...select.options].map(option => option.value)
    );

    [...new Set(values)].sort(compareVersions).forEach(value => {
      if (existing.has(value)) return;

      const option = document.createElement("option");
      option.value = value;
      option.textContent = value;
      select.appendChild(option);
    });
  }

  
  async function fetchReleasePage(page) {
    const response = await fetch(
      `${API}?per_page=${PAGE_SIZE}&page=${page}`,
      {
        headers: {
          Accept: "application/vnd.github+json"
        }
      }
    );

    if (!response.ok) {
      throw new Error(`GitHub API returned HTTP ${response.status}`);
    }

    const data = await response.json();

    if (!Array.isArray(data)) {
      throw new Error("GitHub returned an invalid release response.");
    }

    const linkHeader = response.headers.get("Link") || "";
    hasMore = /rel="next"/.test(linkHeader);

    return data;
  }


  function prepareRelease(raw) {
    return {
      version: raw.tag_name || "Unknown",
      title: raw.name || raw.tag_name || "Untitled release",
      date: raw.published_at || raw.created_at,
      body: raw.body || "",
      features: getFeatures(raw.body),
      minecraft: getMinecraftCompatibility(raw),
      loaders: getLoaders(raw),
      prerelease: raw.prerelease,
      draft: raw.draft,
      url: raw.html_url || RELEASES_URL,
      assets: raw.assets || []
    };
  }

  function render() {
    const query = search.value.trim().toLowerCase();

    let filtered = releases.filter(release => {
      const searchable = [
        release.version,
        release.title,
        release.body,
        ...release.features,
        ...release.loaders
      ].join(" ").toLowerCase();

      return searchable.includes(query) &&
        (versionFilter.value === "all" ||
          release.version === versionFilter.value) &&
        supportsMinecraft(release, minecraftFilter.value) &&
        (loaderFilter.value === "all" ||
          release.loaders.includes(loaderFilter.value));
    });

    if (sort.value === "oldest") {
      filtered.sort((a, b) => new Date(a.date) - new Date(b.date));
    } else if (sort.value === "version") {
      filtered.sort((a, b) =>
        compareVersions(
          b.version.replace(/^v/i, ""),
          a.version.replace(/^v/i, "")
        )
      );
    } else {
      filtered.sort((a, b) => new Date(b.date) - new Date(a.date));
    }

    list.innerHTML = filtered.map(release => {
      const isLatest = release.version === releases[0]?.version;

      return `
        <article class="release-card">
          <div class="release-card-top">
            <div class="release-card-version">
              <span class="release-version-prefix">v</span>${escapeHTML(release.version)}
            </div>

            <div class="release-card-badges">
              ${isLatest
                ? '<span class="release-badge release-badge-current">LATEST</span>'
                : ""}
              ${release.prerelease
                ? '<span class="release-badge">PRERELEASE</span>'
                : ""}
            </div>
          </div>

          <div class="release-card-info">
            <div class="release-card-date">${formatDate(release.date)}</div>
            <h3>${escapeHTML(release.title)}</h3>
          </div>

          <div class="release-card-details">
            <div class="release-detail-group">
              <span class="release-detail-label">MINECRAFT</span>
              <div class="release-tags">
                <span>
                  ${[
                    ...release.minecraft.minimums.map(v => escapeHTML(v) + "+"),
                    ...release.minecraft.exact.map(escapeHTML)
                  ].join(", ") || "Not specified"}
                </span>
              </div>
            </div>

            <div class="release-detail-group">
              <span class="release-detail-label">LOADERS</span>
              <div class="release-tags">
                ${release.loaders.length
                  ? release.loaders.map(loader =>
                      `<span>${escapeHTML(loader)}</span>`
                    ).join("")
                  : "<span>Not specified</span>"}
              </div>
            </div>
          </div>

          <div class="release-expandable">
            <details class="release-details">
              <summary>What changed</summary>
              <ul>
                ${release.features.map(feature =>
                  `<li>${escapeHTML(feature)}</li>`
                ).join("")}
              </ul>
            </details>

            ${release.assets.length ? `
              <details class="release-details">
                <summary>Show release assets (${release.assets.length})</summary>
                <div class="release-asset-buttons">
                  ${release.assets.map(asset => `
                    <a class="release-asset-button"
                       href="${escapeHTML(asset.browser_download_url)}"
                       target="_blank"
                       rel="noopener noreferrer">
                      <span>${escapeHTML(asset.name)}</span>
                      <span class="asset-download-icon">↓</span>
                    </a>
                  `).join("")}
                </div>
              </details>
            ` : ""}
          </div>

          <div class="release-card-footer">
            <span class="mono">SSMP / ${escapeHTML(release.version)}</span>
            <a href="${escapeHTML(release.url)}"
               target="_blank" rel="noopener noreferrer">
              View on GitHub ↗
            </a>
          </div>
        </article>
      `;
    }).join("");

    resultsLabel.textContent =
      `Showing ${filtered.length} of ${releases.length} releases`;

    empty.hidden = filtered.length !== 0;
    list.hidden = filtered.length === 0;
  }

  function reset() {
    search.value = "";
    sort.value = "newest";
    versionFilter.value = "all";
    minecraftFilter.value = "all";
    loaderFilter.value = "all";
    render();
  }


  async function loadMoreReleases() {
    if (isLoading || !hasMore) return;

    isLoading = true;
    loadMoreButton.disabled = true;
    loadMoreButton.textContent = "Loading releases...";

    try {
      const rawReleases = await fetchReleasePage(currentPage);

      const newReleases = rawReleases
        .filter(release => !release.draft)
        .map(prepareRelease);

      releases.push(...newReleases);
      currentPage++;

      addOptions(versionFilter, newReleases.map(r => r.version));
      addOptions(loaderFilter, newReleases.flatMap(r => r.loaders));

      count.textContent = releases.length;
      render();

    } catch (error) {
      console.error("Failed to load more releases:", error);
      loadMoreButton.textContent = "Couldn't load. Try again ↓";
    } finally {
      isLoading = false;
      loadMoreButton.disabled = false;

      if (hasMore) {
        loadMoreButton.hidden = false;

        if (loadMoreButton.textContent === "Loading releases...") {
          loadMoreButton.textContent = "Show more releases ↓";
        }
      } else {
        loadMoreButton.hidden = true;
      }
    }
  }


  
  async function initialize() {
    list.innerHTML = `
      <div class="release-empty">
        <p>Fetching the latest releases from GitHub...</p>
      </div>
    `;

    try {
      currentPage = 1;

      const rawReleases = await fetchReleasePage(currentPage);

      releases = rawReleases
        .filter(release => !release.draft)
        .map(prepareRelease);

      currentPage++;

      addOptions(versionFilter, releases.map(r => r.version));
      addOptions(minecraftFilter, MINECRAFT_VERSIONS);
      addOptions(loaderFilter, releases.flatMap(r => r.loaders));

      count.textContent = releases.length;
      render();

      loadMoreButton.hidden = !hasMore;

    } catch (error) {
      console.error("SSMP release loading failed:", error);

      list.innerHTML = `
        <div class="release-empty">
          <h3>Couldn't load releases.</h3>
          <p>${escapeHTML(error.message)}</p>
          <a class="text-link" href="${RELEASES_URL}"
             target="_blank" rel="noopener noreferrer">
            Open GitHub releases ↗
          </a>
        </div>
      `;
    }
  }


  [search, sort, versionFilter, minecraftFilter, loaderFilter]
    .forEach(control => {
      control.addEventListener(
        control === search ? "input" : "change",
        render
      );
    });

  document.getElementById("reset-filters")
    .addEventListener("click", reset);

  document.getElementById("empty-reset")
    .addEventListener("click", reset);


  loadMoreButton.addEventListener("click", loadMoreReleases);


  const menuButton = document.getElementById("menu-toggle");
  const navigation = document.getElementById("main-nav");

  if (menuButton && navigation) {
    menuButton.addEventListener("click", () => {
      const open = menuButton.getAttribute("aria-expanded") === "true";

      menuButton.setAttribute("aria-expanded", String(!open));
      menuButton.setAttribute("aria-label",
        open ? "Open navigation" : "Close navigation");

      navigation.classList.toggle("open", !open);
    });

    navigation.querySelectorAll("a").forEach(link => {
      link.addEventListener("click", () => {
        navigation.classList.remove("open");
        menuButton.setAttribute("aria-expanded", "false");
        menuButton.setAttribute("aria-label", "Open navigation");
      });
    });
  }

  const year = document.getElementById("year");
  if (year) year.textContent = new Date().getFullYear();

  initialize();
})();
