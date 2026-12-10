(() => {
  "use strict";

  const menuButton = document.getElementById("menu-toggle");
  const navigation = document.getElementById("main-nav");
  const navLinks = [...document.querySelectorAll(".nav-link")];
  const sections = [...document.querySelectorAll("main section[id]")];

  // Mobile navigation
  if (menuButton && navigation) {
    menuButton.addEventListener("click", () => {
      const isOpen = menuButton.getAttribute("aria-expanded") === "true";

      menuButton.setAttribute("aria-expanded", String(!isOpen));
      navigation.classList.toggle("open", !isOpen);

      menuButton.setAttribute(
        "aria-label",
        isOpen ? "Open navigation" : "Close navigation"
      );
    });

    navLinks.forEach((link) => {
      link.addEventListener("click", () => {
        navigation.classList.remove("open");
        menuButton.setAttribute("aria-expanded", "false");
        menuButton.setAttribute("aria-label", "Open navigation");
      });
    });

    document.addEventListener("click", (event) => {
      if (
        !navigation.contains(event.target) &&
        !menuButton.contains(event.target)
      ) {
        navigation.classList.remove("open");
        menuButton.setAttribute("aria-expanded", "false");
        menuButton.setAttribute("aria-label", "Open navigation");
      }
    });
  }

  // Active navigation link based on scroll position
  if (
    "IntersectionObserver" in window &&
    sections.length &&
    navLinks.length
  ) {
    const observer = new IntersectionObserver(
      (entries) => {
        entries.forEach((entry) => {
          if (!entry.isIntersecting) return;

          navLinks.forEach((link) => {
            const active =
              link.getAttribute("href") === `#${entry.target.id}`;

            link.classList.toggle("active", active);
          });
        });
      },
      {
        rootMargin: "-28% 0px -58% 0px",
        threshold: 0
      }
    );

    sections.forEach((section) => observer.observe(section));
  }

  // Automatic footer year
  const year = document.getElementById("year");

  if (year) {
    year.textContent = new Date().getFullYear();
  }
})();


/* Community reviews */

const reviewForm = document.getElementById("review-form");

if (reviewForm) {
    const ratingInput = document.getElementById("review-rating");
    const ratingButtons = document.querySelectorAll("#rating-picker button");
    const reviewList = document.getElementById("review-list");
    const reviewStatus = document.getElementById("review-status");

    function setRating(rating) {
        ratingInput.value = rating;

        ratingButtons.forEach(button => {
            const selected = Number(button.dataset.rating) <= rating;
            button.classList.toggle("selected", selected);
            button.setAttribute("aria-pressed", String(selected));
        });
    }

    ratingButtons.forEach(button => {
        button.addEventListener("click", () => {
            setRating(Number(button.dataset.rating));
        });
    });

    setRating(5);

    async function loadReviews() {
        try {
            const response = await fetch("/api/reviews");
            if (!response.ok) throw new Error("Unable to load reviews.");

            const data = await response.json();

            document.getElementById("review-average").textContent =
                data.average ? Number(data.average).toFixed(1) : "—";

            document.getElementById("review-count").textContent =
                `${data.total} approved reviews`;

            reviewList.replaceChildren();

            if (!data.reviews.length) {
                reviewList.textContent = "No approved reviews yet. Be the first!";
                return;
            }

            data.reviews.forEach(review => {
                const card = document.createElement("article");
                card.className = "review-card";

                const name = document.createElement("h4");
                name.textContent = review.name;

                const stars = document.createElement("div");
                stars.className = "review-card-stars";
                stars.textContent = "★".repeat(review.rating) +
                    "☆".repeat(5 - review.rating);

                const comment = document.createElement("p");
                comment.textContent = review.comment;

                const date = document.createElement("time");
                date.textContent = new Date(review.created_at)
                    .toLocaleDateString();

                card.append(name, stars, comment, date);
                reviewList.append(card);
            });
        } catch (error) {
            reviewList.textContent = "Reviews are temporarily unavailable.";
        }
    }

    reviewForm.addEventListener("submit", async event => {
        event.preventDefault();

        const submitButton = reviewForm.querySelector('button[type="submit"]');
        submitButton.disabled = true;
        reviewStatus.textContent = "Submitting...";

        const payload = {
            name: document.getElementById("review-name").value.trim(),

            rating: Number(ratingInput.value),
            comment: document.getElementById("review-comment").value.trim(),
            website: reviewForm.elements.website.value
        };

        try {
            const response = await fetch("/api/reviews", {
                method: "POST",
                headers: { "Content-Type": "application/json" },
                body: JSON.stringify(payload)
            });

            const result = await response.json();

            if (!response.ok) {
                throw new Error(result.error || "Submission failed.");
            }

            reviewForm.reset();
            setRating(5);
            reviewStatus.textContent = "Thanks! Your review is awaiting approval.";
        } catch (error) {
            reviewStatus.textContent = error.message;
        } finally {
            submitButton.disabled = false;
        }
    });

    loadReviews();
}
