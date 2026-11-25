# Changelog

All notable changes to this project will be documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.0.0/),
and this project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [5.2.8]
> 25 Nov 2026

### Changed

- [maven-release-plugin] prepare for next development iteration ([727117f](https://github.com/KomMonitor/data-management/commit/727117f72ccb17527f0c4d1db667033d03df0bc4))
- Raise eclipse-temurin base image ([a8dc159](https://github.com/KomMonitor/data-management/commit/a8dc159644f6b4ad70f4b48d2c195a1e8304fe32))

## [5.2.7]
>  5 Nov 2026

### Added

- Add git cliff changelog generation to release process ([94af9e7](https://github.com/KomMonitor/data-management/commit/94af9e7503dd49992629c612317461ad149d1048))

### Changed

- Update changelog ([2c1526f](https://github.com/KomMonitor/data-management/commit/2c1526f3624b6482eca134af3c282a03b6f81d4a))
- Update base image ([e0b46e8](https://github.com/KomMonitor/data-management/commit/e0b46e8e37e1af559b88512e5ef1f5ef81104185))
- [maven-release-plugin] Update CHANGELOG.md ([498a2fd](https://github.com/KomMonitor/data-management/commit/498a2fda199956866cf1bead723779e5d3892931))
- [maven-release-plugin] prepare release v5.2.7 ([101ab72](https://github.com/KomMonitor/data-management/commit/101ab72f073523651da2a5f0bc53bc3ad0aafc5e))

### Removed

- Remove duplicat dep ([9e31ff2](https://github.com/KomMonitor/data-management/commit/9e31ff2f35da9ae63939ae1c6863ea8b18e5f133))

## [5.2.6]
> 17 Jun 2026

### Added

- Add an additional global proxy selector enforcing proxy routing deep in Javas networking tier if necessary - with debug logs ([2c352f4](https://github.com/KomMonitor/data-management/commit/2c352f4739918700298d9acb2b00096906e14e05))

### Changed

- [maven-release-plugin] prepare for next development iteration ([6c4657f](https://github.com/KomMonitor/data-management/commit/6c4657f420d80755182b919832ce152b85dbf7b4))
- [maven-release-plugin] Update CHANGELOG.md ([c8d917f](https://github.com/KomMonitor/data-management/commit/c8d917ffdaf16afb909cfddf7bf83eebcb9c6b0b))
- [maven-release-plugin] prepare release v5.2.6-beta.1 ([a89d1e0](https://github.com/KomMonitor/data-management/commit/a89d1e0659ad72b0593daef9d3a5c5fdb7df9a59))
- [maven-release-plugin] prepare for next development iteration ([8843988](https://github.com/KomMonitor/data-management/commit/88439884afc02c6154dc498c6f0600ff91e1bc96))
- [maven-release-plugin] Update CHANGELOG.md ([ee153b1](https://github.com/KomMonitor/data-management/commit/ee153b1dff6c28c03da454925bfe1f346958ea5c))
- [maven-release-plugin] prepare release v5.2.6-beta.2 ([904ce19](https://github.com/KomMonitor/data-management/commit/904ce1928c3a7d0fb10ceba04393ae5ab73257f3))
- [maven-release-plugin] prepare for next development iteration ([2735d88](https://github.com/KomMonitor/data-management/commit/2735d88d8f1d57055e50232457c7764638c448f0))
- [maven-release-plugin] Update CHANGELOG.md ([aa7c6e8](https://github.com/KomMonitor/data-management/commit/aa7c6e802538f9b2b8498b442afd3e0d94cd60af))
- [maven-release-plugin] prepare release v5.2.6 ([6340a6f](https://github.com/KomMonitor/data-management/commit/6340a6f4e179eb0843dbf0ed5dd082adbd96961e))
- [maven-release-plugin] prepare for next development iteration ([539cce8](https://github.com/KomMonitor/data-management/commit/539cce872bc14eff50fd814f2ed8f63f68417997))
- [maven-release-plugin] prepare release v5.2.6 ([0daf6a1](https://github.com/KomMonitor/data-management/commit/0daf6a15975620d81da96a2d42ecad00cba8345b))

### Fixed

- Fix proxied restEasy client setup for keycloak admin communication ([2b89cda](https://github.com/KomMonitor/data-management/commit/2b89cdae599c70f10124cfa56705ac527dd7cd00))

## [5.2.5]
> 15 Jun 2026

### Changed

- [maven-release-plugin] prepare for next development iteration ([a706c39](https://github.com/KomMonitor/data-management/commit/a706c3971169f81735fab822c478bd1eb51dddfd))
- [maven-release-plugin] Update CHANGELOG.md ([ae59755](https://github.com/KomMonitor/data-management/commit/ae59755db50e78a64653bd33e50d378c3a16dd1e))
- [maven-release-plugin] prepare release v5.2.5 ([8decce5](https://github.com/KomMonitor/data-management/commit/8decce5cbef51dbe31c72b9fdeb166d9d72ebccf))

### Fixed

- Fix proxy inclusion in resteasy client based Keycloak communication for user group management ([e6e4699](https://github.com/KomMonitor/data-management/commit/e6e4699e32370af004ff285bf44192a818b82bfd))

## [5.2.4]
>  8 Jun 2026

### Changed

- [maven-release-plugin] prepare for next development iteration ([aa8699d](https://github.com/KomMonitor/data-management/commit/aa8699d0f2d09a154db2416e2efcd3130bba9213))
- Refine implementation for proxy setup - add proxy config bean for RestEasy client necessary for keycloak admin cli requests ([64d0eff](https://github.com/KomMonitor/data-management/commit/64d0eff592113fe395424527ac634279cbaf5c6d))
- [maven-release-plugin] Update CHANGELOG.md ([3615dc6](https://github.com/KomMonitor/data-management/commit/3615dc6e25fb41d9df7d66f60611a7049d0d3b67))
- [maven-release-plugin] prepare release v5.2.4 ([7800517](https://github.com/KomMonitor/data-management/commit/78005170a107b1372b0ce38f778cac47f872899a))

## [5.2.3]
>  1 Jun 2026

### Added

- Add management for web services to user favourites ([189f996](https://github.com/KomMonitor/data-management/commit/189f99679616c134cebcf70ace1ad715af60660b))

### Changed

- [maven-release-plugin] prepare for next development iteration ([c102087](https://github.com/KomMonitor/data-management/commit/c10208735a032b503db1449cbe5b4dd909f4ca62))
- [maven-release-plugin] Update CHANGELOG.md ([4286013](https://github.com/KomMonitor/data-management/commit/4286013f5b9161d5603cfcff0dd55808049d3951))
- [maven-release-plugin] prepare release v5.2.3 ([09daaf6](https://github.com/KomMonitor/data-management/commit/09daaf65fcb24810ebc67333c2fc43df9a809662))

## [5.2.2]
> 21 May 2026

### Changed

- [maven-release-plugin] Update CHANGELOG.md ([9c6f7f0](https://github.com/KomMonitor/data-management/commit/9c6f7f015c4ac77092f90ba38cdb53ea6bd9f21d))
- [maven-release-plugin] prepare release v5.2.2 ([55a7b98](https://github.com/KomMonitor/data-management/commit/55a7b988a7a81754459afa50a31cf29f9cd064d3))

## [5.2.1]
> 30 Apr 2026

### Changed

- Raise version tags ([5a2c4ea](https://github.com/KomMonitor/data-management/commit/5a2c4ea0aa60a48f5087dc4037acb632e01bf29c))
- [maven-release-plugin] Update CHANGELOG.md ([280171c](https://github.com/KomMonitor/data-management/commit/280171c613fb813318e4946aa4c2f185ab358491))
- [maven-release-plugin] prepare release v5.2.1 ([826a4cd](https://github.com/KomMonitor/data-management/commit/826a4cd7afdd88aefdffcbf2c8a3da48a6df03b5))

## [5.2.0]
> 20 Apr 2026

### Changed

- Adjust docker-compose setup ([d99a8ad](https://github.com/KomMonitor/data-management/commit/d99a8adf0093cca170198ecd4b6f34e578c0f9ef))
- [maven-release-plugin] Update CHANGELOG.md ([b9f9ed0](https://github.com/KomMonitor/data-management/commit/b9f9ed09e1a7f26c5c2b7e7b8d85f038408618ff))
- [maven-release-plugin] prepare release v5.2.0 ([31e3145](https://github.com/KomMonitor/data-management/commit/31e31453f12b5c4916fe792b938d0330e6cc4f5e))
- Revert springdoc-openapi-starter-webmvc-ui version update ([0ce727e](https://github.com/KomMonitor/data-management/commit/0ce727eabfc09a8c5ef2e652a0923462d44847ae))

## [5.1.6]
> 25 Feb 2026

### Changed

- [maven-release-plugin] prepare for next development iteration ([e1bdf79](https://github.com/KomMonitor/data-management/commit/e1bdf7963ea15d73ddb4a3eef04c9ed1bf895e20))
- Merge branch 'master' into fix/update-features-timestamp-order-bug ([fb35879](https://github.com/KomMonitor/data-management/commit/fb35879ea1c35cc6451e49f7d489fedf5b977e9d))
- Adjust test class ([53f9130](https://github.com/KomMonitor/data-management/commit/53f9130601309fc2858b8f1d109f5b508ebf7728))
- [maven-release-plugin] Update CHANGELOG.md ([1558369](https://github.com/KomMonitor/data-management/commit/15583698e26bb1784172be9d58ecb1aa79db6f58))
- [maven-release-plugin] prepare release v5.1.6 ([cd648a6](https://github.com/KomMonitor/data-management/commit/cd648a6e105becbe4c9169db5487c7d02a2d731d))

## [5.1.5]
> 21 Jan 2026

### Added

- Add display order to entity ([91339d1](https://github.com/KomMonitor/data-management/commit/91339d17dff0adb67b4186e5e4e32703ca023a91))
- Add seperated indicators and georesource topic order handling ([9318a95](https://github.com/KomMonitor/data-management/commit/9318a95f584b5fbf9ad1af1028db42e9a0c3014d))
- Add authorization to new topic display order endpoints ([739ef63](https://github.com/KomMonitor/data-management/commit/739ef63797064a85bfff08d2bdacc71e29e387e4))
- Add export service repository ([64a918a](https://github.com/KomMonitor/data-management/commit/64a918a0629c6e145cf4df7aa8cc00e4def8f689))
- Add double column name handling ([f7fd57e](https://github.com/KomMonitor/data-management/commit/f7fd57e416493254011c3e07beeb82318551fe87))
- Add entities and repository for hadling web services ([591c08f](https://github.com/KomMonitor/data-management/commit/591c08fcccabf062015187b975b7762b5b79ccf4))
- Add options to prevent regeneration for unchanged model and API classes ([128bdd0](https://github.com/KomMonitor/data-management/commit/128bdd0e510d30357d379fc95ad04d4b6045643d))
- Add missing messages ([6e09c4a](https://github.com/KomMonitor/data-management/commit/6e09c4a1a2729df5584e26aa99924390cb105fc2))
- Add filtering to endpoint for web services ([3bb8ee7](https://github.com/KomMonitor/data-management/commit/3bb8ee7575e80d1b189c7b6d7c977677d3a463e6))

### Changed

- [maven-release-plugin] prepare for next development iteration ([46b0ab9](https://github.com/KomMonitor/data-management/commit/46b0ab9a5c4d2827f443e45acb91fde795646a2c))
- Regenerate model classes ([9f75c8b](https://github.com/KomMonitor/data-management/commit/9f75c8b2e8ce427868ab787d12c2c8015b778fab))
- Regenerate API classes ([ba7207b](https://github.com/KomMonitor/data-management/commit/ba7207b63299f48ea4dfef3c6f412504f597fbf5))
- Regenerate model classes ([ceb0274](https://github.com/KomMonitor/data-management/commit/ceb0274a5ad5e456fe199f1f769f6d3616a13822))
- Reformat code ([b9148a5](https://github.com/KomMonitor/data-management/commit/b9148a50b4be5e7b4984c8d6545eb9ba77cebc5e))
- Implement sorting topics ([dd82e22](https://github.com/KomMonitor/data-management/commit/dd82e22de017fd45c69633ee5798cbd175156318))
- Make display order sorting for topics default ([ba8a1d2](https://github.com/KomMonitor/data-management/commit/ba8a1d2128923ba9546c02848812862c6018402d))
- Raise SNAPSHOT version ([e4dab32](https://github.com/KomMonitor/data-management/commit/e4dab32eff441ea2b6595740e595ccb63f3451f9))
- Replace deprecated annotation ([fba6255](https://github.com/KomMonitor/data-management/commit/fba6255bd60f458492de36aaf731b39afc2266da))
- Implement main topic sorting ([09591ba](https://github.com/KomMonitor/data-management/commit/09591ba8c9a87e490c963b2420199b3712aeb2a2))
- Implement topic type filtering ([c61ce83](https://github.com/KomMonitor/data-management/commit/c61ce836dc0e80e7c945df7093fef665e7ea90ae))
- Generate models and API for topic order mode ([71071aa](https://github.com/KomMonitor/data-management/commit/71071aa5b265f70ff0ac963021d02bb60d6444e5))
- Implement setting the display order mode ([3bcbe9e](https://github.com/KomMonitor/data-management/commit/3bcbe9ea54811be66fef801bd97751de9bc644b9))
- Update docker dev setup ([317fd56](https://github.com/KomMonitor/data-management/commit/317fd565ce95780f5049d50d9a6aec94c00aca81))
- Unify display order endpoint paths ([98eb248](https://github.com/KomMonitor/data-management/commit/98eb248c4310bab4a9f0407c9da108a330793f09))
- Implement topic filtering strategies ([0e2fe2d](https://github.com/KomMonitor/data-management/commit/0e2fe2d17d034545b81a3a1b5079ce5f790ce038))
- Apply refactoring ([c95248d](https://github.com/KomMonitor/data-management/commit/c95248d4457112c675285e5ce0898cef046e3a32))
- Init GeoPackage export ([4919ef7](https://github.com/KomMonitor/data-management/commit/4919ef72ee2b5eaa9ad803c32b7e5f4fe108ae6c))
- Refactor controller ([109df2a](https://github.com/KomMonitor/data-management/commit/109df2a4a04a9470555249e8b278d761d696d103))
- Refactor feature fetching from database ([b58e6e6](https://github.com/KomMonitor/data-management/commit/b58e6e6cf9336868b5e46f2e0bb4c4f1c9dd0d56))
- Implement export endpoint for GeoPackage format ([6c3d6f1](https://github.com/KomMonitor/data-management/commit/6c3d6f11e28885e41bd21c242699aa24c07a01aa))
- Apply refactoring ([8bb13e9](https://github.com/KomMonitor/data-management/commit/8bb13e9fd0493c77f9ff7f74a3c3a29fcd3f987b))
- Improve ID handling ([b17b03a](https://github.com/KomMonitor/data-management/commit/b17b03a9eda7a05c3a7c1c77f8aa0dffa407e223))
- Implement different export endpoints for indicators and georesources ([30ce3d6](https://github.com/KomMonitor/data-management/commit/30ce3d6f31d5b935a8a94fca4d33004d2bee9877))
- Apply refactoring ([35823ef](https://github.com/KomMonitor/data-management/commit/35823eff2c3ea9a9e33703aee1509082c3e2a777))
- Merge branch 'feature/export' into develop ([65a89b2](https://github.com/KomMonitor/data-management/commit/65a89b21dd983250f21885f9dd2cae99b2b29f16))
- Update Keycloak dev config ([1f2e4bf](https://github.com/KomMonitor/data-management/commit/1f2e4bf0ef810a33a94ebde204b319d037404641))
- Enhance schema by web service tables ([05f2bff](https://github.com/KomMonitor/data-management/commit/05f2bffea4343d9c8fd1d06c1bb195438b877747))
- Generate latest model classes ([ddb1fb2](https://github.com/KomMonitor/data-management/commit/ddb1fb2bbf0f3593700fdd6a28fd736a83d36671))
- Refactor retrieving permission and orga entities ([2f5d3af](https://github.com/KomMonitor/data-management/commit/2f5d3af9db7af82207c6bd099c9ddd117dc71540))
- Regenerate models ([b043e82](https://github.com/KomMonitor/data-management/commit/b043e822933a305312b1358f2b40b7e581346b94))
- Refactor georesource manager ([a8a13bb](https://github.com/KomMonitor/data-management/commit/a8a13bbe80f41949adf055f38962abd1c1865d29))
- Init API for web services ([8bc1967](https://github.com/KomMonitor/data-management/commit/8bc19670760af4e3cd5f4aa9b4fcd6945718dabb))
- Rename methods of LastModificationManager ([ad99e3a](https://github.com/KomMonitor/data-management/commit/ad99e3a3849e456b78a6d7743f52b96f3fe9a20c))
- Enhance and refactor last modification manager ([276fdeb](https://github.com/KomMonitor/data-management/commit/276fdeb4c0f14e542475913da0e82be589030376))
- Regenerate models ([0d17712](https://github.com/KomMonitor/data-management/commit/0d17712f9ea3bea8f8980cfb9454e06ef0c4fabe))
- Enhance favourites by web services ([67c858a](https://github.com/KomMonitor/data-management/commit/67c858a7aec694802b519f4d5b5e97933ce4b3c7))
- Enhance security to support web service endpoints ([3cf8f5e](https://github.com/KomMonitor/data-management/commit/3cf8f5edc63c271985711dd7af7a7bb4858ac130))
- Implement adding and deletion of web services ([f0b356e](https://github.com/KomMonitor/data-management/commit/f0b356efec936731f5ab00807efee46b456fd70c))
- Implement endpoints for retrieving web services and their permissions ([8236d54](https://github.com/KomMonitor/data-management/commit/8236d54ec474361ca5d2879af280d0c077703f9c))
- Regenerate model classes ([d59e076](https://github.com/KomMonitor/data-management/commit/d59e0762f5618fcec8ea6c738ee5f83e9f78cbc6))
- Refactor GeoresourceController ([9fcb3cb](https://github.com/KomMonitor/data-management/commit/9fcb3cb45071305d9c7fa1d5582c9d1f6b6313a0))
- Implement permission and ownership update for web services ([25d9027](https://github.com/KomMonitor/data-management/commit/25d9027dced3906a4c5335e23c79aab4a0c53d3f))
- Generate public web services API class ([63c482c](https://github.com/KomMonitor/data-management/commit/63c482c0f40108e7016b7c902ba08eeda9bdccce))
- Implement controller for public web services ([4680a03](https://github.com/KomMonitor/data-management/commit/4680a0300e86efef420d1e4d0a08f7e8008c77ee))
- Refine models and apply fixes ([d2e0adf](https://github.com/KomMonitor/data-management/commit/d2e0adf19b29f4dcc29d37b9868f12d1091de15f))
- Merge branch 'master' into develop ([9a164f0](https://github.com/KomMonitor/data-management/commit/9a164f08048ad06a27a11687ad4da21dd9223379))
- Prepare hotfix release ([40a2c64](https://github.com/KomMonitor/data-management/commit/40a2c6432ec1b4fb34ddfe7d94f94075d507a316))
- [maven-release-plugin] Update CHANGELOG.md ([2218600](https://github.com/KomMonitor/data-management/commit/2218600c5dc9a706dab392268be68d0e083752cc))
- [maven-release-plugin] prepare release v5.1.5 ([66036dd](https://github.com/KomMonitor/data-management/commit/66036ddfe6cffcf648dab3870c652300aba973cf))

### Fixed

- Fix display order type ([7187851](https://github.com/KomMonitor/data-management/commit/7187851730e127ed69daa2d9112e6a0c4532ca00))
- Fix property naming ([3795aa5](https://github.com/KomMonitor/data-management/commit/3795aa5c8a462bdafaf01ce011dbd7ee618cb087))
- Fix a bug, where on POST to topics that have one or more subtopics included in request body, subtopic handling failed when initial main entity has no prior subtopics ([ac904c1](https://github.com/KomMonitor/data-management/commit/ac904c12b4fef04ae18ea8ee94aa96060e7f15e5))

## [5.1.4]
>  7 Nov 2025

### Changed

- [maven-release-plugin] prepare for next development iteration ([70fff0a](https://github.com/KomMonitor/data-management/commit/70fff0a6c716c2a8a14a22c268c407eea613d11c))
- [maven-release-plugin] Update CHANGELOG.md ([8b61c84](https://github.com/KomMonitor/data-management/commit/8b61c841d248280d944bb93059bfea035f621c4a))
- [maven-release-plugin] prepare release v5.1.4 ([238ab2a](https://github.com/KomMonitor/data-management/commit/238ab2a0904909c65fca1b0fe8ffb0a391296fa9))

### Fixed

- Fix indicator name updating for joined table ([3b0b9eb](https://github.com/KomMonitor/data-management/commit/3b0b9eb4a1fe1b5f7b16827ff5fe67aca4b16ce3))

## [5.1.3]
>  8 Oct 2025

### Changed

- [maven-release-plugin] prepare for next development iteration ([9d932be](https://github.com/KomMonitor/data-management/commit/9d932be1de189094b943b83f9d775461e780aded))
- Refine exception handling ([378a542](https://github.com/KomMonitor/data-management/commit/378a542cb94b0e4985cde70d61ac2a8f70d4704b))
- [maven-release-plugin] Update CHANGELOG.md ([29eec33](https://github.com/KomMonitor/data-management/commit/29eec33de3b7962e876acec0a594318feba734d3))
- [maven-release-plugin] prepare release v5.1.3 ([105bb5d](https://github.com/KomMonitor/data-management/commit/105bb5d5502b4aa370ca1d34274761225efb4721))

## [5.1.2]
>  8 Oct 2025

### Added

- Add logs and update base run image ([fb31ad6](https://github.com/KomMonitor/data-management/commit/fb31ad697044d38945a82aeb2d347c8412db141f))

### Changed

- [maven-release-plugin] prepare for next development iteration ([b21c974](https://github.com/KomMonitor/data-management/commit/b21c9749349d46e93874b059826cd823d884dfa7))
- [maven-release-plugin] Update CHANGELOG.md ([1e5ad2e](https://github.com/KomMonitor/data-management/commit/1e5ad2eae7d85116b1deb718cbf4137a1d8065ca))
- [maven-release-plugin] prepare release v5.1.2 ([bf1de20](https://github.com/KomMonitor/data-management/commit/bf1de20b6dc7583c6e6d0b60b3683b7e1e77821d))

## [5.1.1]
> 26 Jun 2025

### Added

- Add unique key constraint for userinfo Keycloak ID ([a78b62e](https://github.com/KomMonitor/data-management/commit/a78b62eea856fc1e716507bd14e1ca371e0e228b))

### Changed

- Merge branch 'master' into develop ([5ad9052](https://github.com/KomMonitor/data-management/commit/5ad90524a661822a843a23566baa62e1d653d103))
- Enhance ignore files ([9c40b7d](https://github.com/KomMonitor/data-management/commit/9c40b7d10c3a9df4db55b0d740028e85f7fdc4ab))
- Raise deps ([9aa0af3](https://github.com/KomMonitor/data-management/commit/9aa0af311dea959428efbc5488acbcfc04943577))
- [maven-release-plugin] Update CHANGELOG.md ([8493d33](https://github.com/KomMonitor/data-management/commit/8493d33ea7f64632320b56c7714545bd510aa52a))
- [maven-release-plugin] prepare release v5.1.1-beta.1 ([c30b77f](https://github.com/KomMonitor/data-management/commit/c30b77f7b6df435bbce9b0e30038334f46fd8d72))
- [maven-release-plugin] prepare for next development iteration ([a1b5d9d](https://github.com/KomMonitor/data-management/commit/a1b5d9d8343135e0dfb59bff983aa1d67e6d0121))
- Regenerate models ([2c6057e](https://github.com/KomMonitor/data-management/commit/2c6057ed9714afc97f8bb36957f6407328a5bbae))
- [maven-release-plugin] Update CHANGELOG.md ([0064fb3](https://github.com/KomMonitor/data-management/commit/0064fb3ba8c8aa7be2bf00b55b4cf3de12c6a267))
- [maven-release-plugin] prepare release v5.1.1-beta.2 ([644efe7](https://github.com/KomMonitor/data-management/commit/644efe70d8e34d976d67bb30b86e0af50d9fdfea))
- [maven-release-plugin] prepare for next development iteration ([57668c9](https://github.com/KomMonitor/data-management/commit/57668c9f028da3f83956a96d1c204ab031752223))
- [maven-release-plugin] Update CHANGELOG.md ([9604d8b](https://github.com/KomMonitor/data-management/commit/9604d8b6a44c65f949f539c2a77aec7b8f67aa66))
- [maven-release-plugin] prepare release v5.1.1 ([ca0c50a](https://github.com/KomMonitor/data-management/commit/ca0c50adeda25235d4dd4553ee2d939a722ccb0a))

### Fixed

- Fix dependecy issues ([a61f391](https://github.com/KomMonitor/data-management/commit/a61f39137b4845154cb592e2408cdec617c39509))

## [5.1.0]
> 28 May 2025

### Added

- Add userinfoid unique constraint ([eea90a9](https://github.com/KomMonitor/data-management/commit/eea90a94e9d982fbbaef1083c053617ea9ddf296))

### Changed

- [maven-release-plugin] prepare for next development iteration ([ff95bc2](https://github.com/KomMonitor/data-management/commit/ff95bc2f552150b600180547f7c983c25803834e))
- Merge branch 'master' into feature/v5/filters-and-favourites ([7fa1aa0](https://github.com/KomMonitor/data-management/commit/7fa1aa06fd1dade78e992148d028ec00d1204a1c))
- [maven-release-plugin] Update CHANGELOG.md ([9b7fe24](https://github.com/KomMonitor/data-management/commit/9b7fe24b768dec0b453b2aea7ddb443f02a5eff6))
- [maven-release-plugin] prepare release v5.1.0-beta.1 ([959658d](https://github.com/KomMonitor/data-management/commit/959658d5e5a3673bd81cfda309ce802899f9e20a))
- [maven-release-plugin] prepare for next development iteration ([4f43249](https://github.com/KomMonitor/data-management/commit/4f4324995601ceff026e736233671d3e6ef80175))
- [maven-release-plugin] Update CHANGELOG.md ([57c873a](https://github.com/KomMonitor/data-management/commit/57c873ac72b8955dd5ccfcbe2c52fd495d24d1f4))
- [maven-release-plugin] prepare release v5.1.0 ([f589fb6](https://github.com/KomMonitor/data-management/commit/f589fb606cb079b1a3153fc7cfc4f21848d3dc0d))
- [maven-release-plugin] prepare for next development iteration ([788e347](https://github.com/KomMonitor/data-management/commit/788e3475e0f4a98dbe98760245a966631848f09c))
- Revert Docker base image version ([0c0d87e](https://github.com/KomMonitor/data-management/commit/0c0d87e785e3314b368050326025672bbf0e8518))

### Fixed

- Fix compiation issues ([d6675f4](https://github.com/KomMonitor/data-management/commit/d6675f4391765912d08b9fa48cf7772959bbe05a))
- Fix filtering for subtopics ([d000603](https://github.com/KomMonitor/data-management/commit/d0006031b7b15970a0103905e651b159931308b5))

## [4.1.5]
> 11 Apr 2025

### Changed

- [maven-release-plugin] prepare for next development iteration ([fb142f8](https://github.com/KomMonitor/data-management/commit/fb142f83b962999bd62c73f3c312154c9d715e27))
- Update dependencies and remove deprecated Keycloak config ([e749b65](https://github.com/KomMonitor/data-management/commit/e749b659a1b2420b21ffe16d85a59a239d2bca0a))
- Rearrange plugin deps ([700dd95](https://github.com/KomMonitor/data-management/commit/700dd95b98d85523f02b8957923b47aee5a40ef4))
- Adapt JTS Jackson module to latest LTS version ([cd69520](https://github.com/KomMonitor/data-management/commit/cd695209e20bbc9d768227f9d6b274fa7adc470f))
- Raise jackson-datatype-jts version ([e45cfa2](https://github.com/KomMonitor/data-management/commit/e45cfa29e2d8cafff07dfdde8254c142f893dce9))
- [maven-release-plugin] Update CHANGELOG.md ([46d646e](https://github.com/KomMonitor/data-management/commit/46d646eb3c76cb457bb8c792a8f95eafea080837))
- [maven-release-plugin] prepare release v4.1.5 ([b45aa9e](https://github.com/KomMonitor/data-management/commit/b45aa9e7b7b6ff6bc07194ad513986414fc42bc9))

### Fixed

- Fix JTS imports ([c6953f4](https://github.com/KomMonitor/data-management/commit/c6953f4f7b0428071af4dfa12f0e56b5b8329da2))

## [4.1.4]
> 20 Mar 2025

### Changed

- [maven-release-plugin] prepare for next development iteration ([8135e27](https://github.com/KomMonitor/data-management/commit/8135e27c95c55fc5f98ab71eaf467e9ccd1b36ea))
- Refine code ([bf8d778](https://github.com/KomMonitor/data-management/commit/bf8d778ce1d4678c5b97e890195d9d058bafba66))
- Adapt classes to dependency changes ([e35a5f8](https://github.com/KomMonitor/data-management/commit/e35a5f8d647c5898aa87e6c03d3c499f6377d27f))
- Merge branch 'feature/geotools-update' ([efff568](https://github.com/KomMonitor/data-management/commit/efff56801acc3af50b2253e18e58173b3456c3d0))
- Rearrange plugin deps ([3fc3071](https://github.com/KomMonitor/data-management/commit/3fc30712204395d5822818a1eb7c317132558fda))
- Adapt JTS Jackson module to latest LTS version ([cded322](https://github.com/KomMonitor/data-management/commit/cded322d8a8a604dbe04bf18b3543f79a467a682))
- [maven-release-plugin] Update CHANGELOG.md ([b8bc254](https://github.com/KomMonitor/data-management/commit/b8bc2546ed8e6dc9f510fdd8a54dc3a9f2343bb8))
- [maven-release-plugin] prepare release v4.1.4 ([1096cb2](https://github.com/KomMonitor/data-management/commit/1096cb2dd9e91c3427094f0c0453171cc6d28e0b))
- [maven-release-plugin] prepare for next development iteration ([9b0743b](https://github.com/KomMonitor/data-management/commit/9b0743b3c32307387b8093ee19303edc670744ce))
- Revert "Fix schema incompatibilities" ([cdf1ebf](https://github.com/KomMonitor/data-management/commit/cdf1ebfa81fb0d51e304d7b1910be90eb6fe4bca))
- Revert "[maven-release-plugin] prepare for next development iteration" ([2f54a29](https://github.com/KomMonitor/data-management/commit/2f54a2915a330c1ce2193e1ecff75c2d5174523d))
- Revert "[maven-release-plugin] prepare release v4.1.4" ([31d0528](https://github.com/KomMonitor/data-management/commit/31d052825857ef5f4054cf2f7bc72d3f36c4f49e))
- Revert "[maven-release-plugin] Update CHANGELOG.md" ([b06c18c](https://github.com/KomMonitor/data-management/commit/b06c18cf96f681566aa4dab93ff1aadd3723b9ae))
- Revert "Adapt JTS Jackson module to latest LTS version" ([a0e9bef](https://github.com/KomMonitor/data-management/commit/a0e9beffebdfc899fc35084cd283da3d44a715ba))
- Revert "Fix JTS imports" ([7a59124](https://github.com/KomMonitor/data-management/commit/7a59124d9ac72436db9d19076d1e597d5e7d05fc))
- Revert "Rearrange plugin deps" ([6e1f935](https://github.com/KomMonitor/data-management/commit/6e1f93541a68f722307524da053f53a29189f9d1))
- Revert "Merge branch 'feature/geotools-update'" ([edd452f](https://github.com/KomMonitor/data-management/commit/edd452f1ed3b002d3b4794577db8a86f82b07d16))
- Update deps and base Docker image ([852755d](https://github.com/KomMonitor/data-management/commit/852755d47d78743b827f53bcf1a9b32f544bd450))
- [maven-release-plugin] Update CHANGELOG.md ([3c8bd29](https://github.com/KomMonitor/data-management/commit/3c8bd29a49ae828b5deaaf51a6c84cca6177f103))
- [maven-release-plugin] prepare release v4.1.4 ([f84b96a](https://github.com/KomMonitor/data-management/commit/f84b96aac04f2e2b71c2e842122bc5b5a8973e88))

### Fixed

- Fix deleting of user favourites when deleting datasets ([fd3743c](https://github.com/KomMonitor/data-management/commit/fd3743ca106feb5dad05911707d789f9cb019c2b))
- Fix JTS imports ([f9fd3f7](https://github.com/KomMonitor/data-management/commit/f9fd3f7bdc91cf056d4328c5eeeecd01acec4802))
- Fix schema incompatibilities ([405621b](https://github.com/KomMonitor/data-management/commit/405621b0f0f8c77843fd6e3f6ef8a723773db058))
- Fix precision updating ([a4381a4](https://github.com/KomMonitor/data-management/commit/a4381a4c0cab402415b4b5d5a81f5805491d1e1b))

## [4.1.3]
> 10 Mar 2025

### Changed

- [maven-release-plugin] prepare for next development iteration ([e35c14c](https://github.com/KomMonitor/data-management/commit/e35c14cafc7aa62be14de2ad8c61b736b3a7eaea))
- Reduce coordinate precision and use TopologyPreservingSimplifier while simplifying geometries ([c1cfc59](https://github.com/KomMonitor/data-management/commit/c1cfc59abd7f809c53464d96c03797ba369ccaaa))
- [maven-release-plugin] Update CHANGELOG.md ([34027f6](https://github.com/KomMonitor/data-management/commit/34027f6fb469b2a9924affdf5417b4b55797f88f))
- [maven-release-plugin] prepare release v4.1.3 ([5db51df](https://github.com/KomMonitor/data-management/commit/5db51df4c9b7d562154fb3f79f7ece0123ebd9ac))

## [4.1.2]
>  9 Mar 2025

### Changed

- [maven-release-plugin] prepare for next development iteration ([87abfad](https://github.com/KomMonitor/data-management/commit/87abfad6f3edadb14eb6b15ed1a71c116a70f390))
- [maven-release-plugin] Update CHANGELOG.md ([21ba324](https://github.com/KomMonitor/data-management/commit/21ba324d4ada17b23f26fcb2aa37941d6540cbc6))
- [maven-release-plugin] prepare release v4.1.2 ([e5b354d](https://github.com/KomMonitor/data-management/commit/e5b354d7de1ca9ec99110d6eb3507cf74e4f6ad0))
- [maven-release-plugin] prepare for next development iteration ([2374a21](https://github.com/KomMonitor/data-management/commit/2374a21d7f0a624f23e2d86241cbf2370f6dace3))
- [maven-release-plugin] Update CHANGELOG.md ([c4581eb](https://github.com/KomMonitor/data-management/commit/c4581ebd9c32e839903e11220a4edf60ed051258))
- [maven-release-plugin] prepare release v4.1.2 ([7123c33](https://github.com/KomMonitor/data-management/commit/7123c337e0de81c8795af4eed2d79977f3d1e563))

### Fixed

- Fix check for empty simplified geometry ([2ab1dab](https://github.com/KomMonitor/data-management/commit/2ab1dab5dbbd0a603596a57b0727e5c6eaa77335))
- Fix simplified geometry check ([d3aace0](https://github.com/KomMonitor/data-management/commit/d3aace0a7576f280a9f5be6a244febdaf34695cd))

## [4.1.1]
>  7 Mar 2025

### Changed

- [maven-release-plugin] prepare for next development iteration ([911f868](https://github.com/KomMonitor/data-management/commit/911f868959a2e5b08310b65d6a4d1d5a873ce1fb))
- Merge branch 'develop' into feature/v5/filters-and-favourites ([b089c38](https://github.com/KomMonitor/data-management/commit/b089c38b850129697e47a7fd89098d6e78e5d6ec))
- [maven-release-plugin] Update CHANGELOG.md ([c52ab80](https://github.com/KomMonitor/data-management/commit/c52ab809ea26417068f4274b4eebed90f7455c64))
- [maven-release-plugin] prepare release v4.1.1 ([c17b2a0](https://github.com/KomMonitor/data-management/commit/c17b2a0c0fa2081f5231a47d408516ed6b6bee75))

### Fixed

- Fix null geometries for siplification process ([611aa16](https://github.com/KomMonitor/data-management/commit/611aa16ae6cef783470a9ec5a1dd07b9a0c24bd0))

## [5.0.0]
> 10 Mar 2025

### Added

- Add precision column for indicators to Liquibase changelog ([5239f35](https://github.com/KomMonitor/data-management/commit/5239f35b5e1cf89e057d4727dc99acaa01f43623))

### Changed

- [maven-release-plugin] prepare for next development iteration ([244a751](https://github.com/KomMonitor/data-management/commit/244a7512a085aaae34a6678ac2bb9b2dd4b647be))
- Merge branch 'master' into feature/v5/filters-and-favourites ([3a3e607](https://github.com/KomMonitor/data-management/commit/3a3e60710a5f2b1474c9d9f1336f9e792d0a0204))
- Make comments for auth clearer ([8d3f24d](https://github.com/KomMonitor/data-management/commit/8d3f24d981b7d9f5b830439fc0d720ef4c1879b4))
- [maven-release-plugin] Update CHANGELOG.md ([fd7edf9](https://github.com/KomMonitor/data-management/commit/fd7edf97bc40a18d264d844c8d3768320fa4f0f1))
- [maven-release-plugin] prepare release v5.0.0-beta.5 ([63abaa0](https://github.com/KomMonitor/data-management/commit/63abaa01e24df262b3eef93c481df2a6eb6dd310))
- [maven-release-plugin] prepare for next development iteration ([e9de5e0](https://github.com/KomMonitor/data-management/commit/e9de5e0bece62866d123d38fe3f23229864581c8))
- [maven-release-plugin] Update CHANGELOG.md ([679924b](https://github.com/KomMonitor/data-management/commit/679924b17e2b70fca89b463d1e79fa932310d325))
- [maven-release-plugin] prepare release v5.0.0-beta.6 ([5d3ccfa](https://github.com/KomMonitor/data-management/commit/5d3ccfa226ff42ff67b356c09613656edb45cf22))
- [maven-release-plugin] prepare for next development iteration ([3f51f65](https://github.com/KomMonitor/data-management/commit/3f51f6508726f231726426b149e7713969c70c9c))
- [maven-release-plugin] Update CHANGELOG.md ([d5ac6f5](https://github.com/KomMonitor/data-management/commit/d5ac6f566215a09b86d810c9f3682a3769357106))
- [maven-release-plugin] prepare release v5.0.0-beta.6 ([252f47f](https://github.com/KomMonitor/data-management/commit/252f47f11ac3cd2d9ac0a3190b452597f6c05adf))
- [maven-release-plugin] prepare for next development iteration ([bdf273c](https://github.com/KomMonitor/data-management/commit/bdf273c5cfbb114847b119de399d5cfcef512210))
- [maven-release-plugin] Update CHANGELOG.md ([c64c258](https://github.com/KomMonitor/data-management/commit/c64c258a4642a4050add2c76d4c355861c525b7f))
- [maven-release-plugin] prepare release v5.0.1-beta.6 ([f271856](https://github.com/KomMonitor/data-management/commit/f271856460b07b5626905e5fe8630ce1f1762ae8))
- [maven-release-plugin] prepare for next development iteration ([9ad05f8](https://github.com/KomMonitor/data-management/commit/9ad05f88a32a397d0e4f24c7101d473ce9456792))
- Merge branch 'develop' of https://github.com/KomMonitor/data-management into develop ([c9e49b7](https://github.com/KomMonitor/data-management/commit/c9e49b7f238ab0db13fc8a4b81f15f7bc12d7d37))
- Use TopologyPreservingSimplifier and reduce coordinate precision depending on simplifyGeometries parameter ([05a2c5c](https://github.com/KomMonitor/data-management/commit/05a2c5ce2a96483a82bad412268c44a4acc57d89))
- [maven-release-plugin] Update CHANGELOG.md ([5f1e856](https://github.com/KomMonitor/data-management/commit/5f1e8568f75e7658d5a714d626a18f2f31909ebe))
- [maven-release-plugin] prepare release v5.0.0-beta.7 ([7d50d48](https://github.com/KomMonitor/data-management/commit/7d50d48455c13a5dca6220217e183c8ce0d12a7a))
- [maven-release-plugin] prepare for next development iteration ([5534d22](https://github.com/KomMonitor/data-management/commit/5534d2237e8fe8ad00f15ce97375f0372277fc40))
- Go back to DouglasPeucker, as TopologyPreservingSimplifier may generate rectangular geometries and prepare for rerelease 5.0.0-beta.7 ([ddaf9e1](https://github.com/KomMonitor/data-management/commit/ddaf9e1694edd1663629133bd89c2dcd7f98fbca))
- [maven-release-plugin] Update CHANGELOG.md ([ec2003a](https://github.com/KomMonitor/data-management/commit/ec2003af0d4871bde80fa5f32aaa98324859c61f))
- [maven-release-plugin] prepare release v5.0.0-beta.7 ([79ebf39](https://github.com/KomMonitor/data-management/commit/79ebf39c9f487b53be5fdabbb278358b93b2513b))
- [maven-release-plugin] prepare for next development iteration ([867dd41](https://github.com/KomMonitor/data-management/commit/867dd41373ffd6b002c65faaff46dd54dc05227e))
- [maven-release-plugin] Update CHANGELOG.md ([13866a0](https://github.com/KomMonitor/data-management/commit/13866a03ba93c3be20bb10d18fc203ce19b209cc))
- [maven-release-plugin] prepare release v5.0.0-beta.7 ([1a9d4c2](https://github.com/KomMonitor/data-management/commit/1a9d4c2252605e8c65b94f66b9cc7777c1bf0a3e))

### Fixed

- Fix null geometries for siplification process ([f9540c0](https://github.com/KomMonitor/data-management/commit/f9540c0f7133c907c18efae9111af7a95c92d97c))
- Fix check for simplified geometry ([a92f13e](https://github.com/KomMonitor/data-management/commit/a92f13efb7224c1ae93adef42e004271485d0223))
- Fix simplified geometry check ([4c17326](https://github.com/KomMonitor/data-management/commit/4c173264d5e6b16eb095508ade4a1e8680500478))
- Fix implementation of coordinate precision and geometry simplification process - tested with Essen geometries ([5fb5917](https://github.com/KomMonitor/data-management/commit/5fb591724be5fe479c083eae6673e996ff1ce0e8))

## [4.1.0]
> 15 Jan 2025

### Added

- Add condition for autowiring role-based AuthInfoProvide ([ea11e68](https://github.com/KomMonitor/data-management/commit/ea11e68c02d1fdceb8a46221d0f07a135a93d082))
- Add skeleton for group based permission evaluation ([4ae0c0f](https://github.com/KomMonitor/data-management/commit/4ae0c0fd0f34ed9f49c1ec6fa25b707a8e14ec24))
- Add initial approach for group based access control ([4485a1a](https://github.com/KomMonitor/data-management/commit/4485a1ae112a03e0fc5ba5ef77738a733db9b537))
- Add missing components ([427ef38](https://github.com/KomMonitor/data-management/commit/427ef38a7b5b7478bd48dc19c503b3c4a67e5016))
- Add null checks for public flag ([dc78a08](https://github.com/KomMonitor/data-management/commit/dc78a086d707c92809a129ac0804c9f3d68fdc6d))
- Add isPublic-flag + parent/child organizationalUnits ([29441fc](https://github.com/KomMonitor/data-management/commit/29441fc76e8261e3f42151f6a8ac1a52af8cd79f))
- Add missing mappings ([b239fae](https://github.com/KomMonitor/data-management/commit/b239fae404de954c8d581fae125ba7b01cf70837))
- Add permission evaluation for updating and deleting organizational units ([26592bb](https://github.com/KomMonitor/data-management/commit/26592bbf0670438ee95b4e7fb81c7498ab74575b))
- Add missing isPublic flag to overview types ([45891b5](https://github.com/KomMonitor/data-management/commit/45891b57c1e1fbdb189ad7c9ce4ed48901c1df16))
- Add permission check for OrganizationalUnit creation ([9b5cf7d](https://github.com/KomMonitor/data-management/commit/9b5cf7d15ba73757ddd5210707a856c9e77be677))
- Add admin permission types ([a2c6ba3](https://github.com/KomMonitor/data-management/commit/a2c6ba369c63d45e610dcd7b04316b8b29d9f83b))
- Add user permission info to OrganizationalUnits ([e1cb6dd](https://github.com/KomMonitor/data-management/commit/e1cb6dd23b04dfeef6b0716f3b87cff218541e5f))
- Add API endpoint to fetch role authorities for a selected organizational unit ([f11f4a7](https://github.com/KomMonitor/data-management/commit/f11f4a7c56b5f5392e6c9b96b899476afc059141))
- Add association of Keycloak view permission for upper groups to sub groups ([3d9eb1e](https://github.com/KomMonitor/data-management/commit/3d9eb1e7f9cca72ff381410d52936e4eb0ef8cc3))
- Add sync for upper grade Keycloak group view permissions ([7c94229](https://github.com/KomMonitor/data-management/commit/7c942291c93d7c11d4e86f6a8aecd9db66ab4aaf))
- Add mandant ID to orga view response ([c42c11c](https://github.com/KomMonitor/data-management/commit/c42c11cfba212e4315301702380dffd0f2561dc2))
- Add i18n for existing georesource and spatial unit error messages ([22faac6](https://github.com/KomMonitor/data-management/commit/22faac6f967794cb38a1393ef1d34ae939e1c994))
- Add Keycloak group initialization for existing organizational units ([77a6181](https://github.com/KomMonitor/data-management/commit/77a618112e8305b469bf8523592ed9f2a47f62ae))
- Add missing properties for Docker setup ([8d8a08f](https://github.com/KomMonitor/data-management/commit/8d8a08f6c6f2ba41a44b3872f3a20d726eef7b9e))
- Add Liquibase base changelog for latest version ([f7b472a](https://github.com/KomMonitor/data-management/commit/f7b472a4ea08f57f0fbf367ac6c5f5335669f102))
- Add Keycloak group initialization ([a9b06c8](https://github.com/KomMonitor/data-management/commit/a9b06c8efe4c506a01291b40d81accb359a81812))
- Add migration strategy property ([b507ae3](https://github.com/KomMonitor/data-management/commit/b507ae3994231803df6d0cce71845d1b62aa43be))
- Add migration setup classes ([0d897d9](https://github.com/KomMonitor/data-management/commit/0d897d9b2858a1e03bac9a8c1f10ae4cc4a1726e))
- Add unnecessary special role deletion ([6562155](https://github.com/KomMonitor/data-management/commit/65621559249be3f823d210e6b35e2f9dd16cf311))
- Add filter endpoint for indicators ([8cdc52a](https://github.com/KomMonitor/data-management/commit/8cdc52ab38b8c287147c1bea29dfdb294be4b8b4))
- Add filter endpoint for georesources ([c5ab632](https://github.com/KomMonitor/data-management/commit/c5ab632f8a89403fd45f84dcc4c3b45fc4eb6892))
- Add missing model class ([8949bc1](https://github.com/KomMonitor/data-management/commit/8949bc1fc0096a644274f885699000722628cd34))
- Add filter endpoints to OAS ([7467ef6](https://github.com/KomMonitor/data-management/commit/7467ef615f00ff3b7884811dae322d4783e6d3c9))
- Add use info model types ([1aaa786](https://github.com/KomMonitor/data-management/commit/1aaa786a750f5daeb8e5d63208facdc94679fac4))
- Add user info entity ([8a8671b](https://github.com/KomMonitor/data-management/commit/8a8671b53e97501cb1193da6878f2feba4ab2cd3))
- Add endpoints to create and fetch additional user infos ([1eb0a69](https://github.com/KomMonitor/data-management/commit/1eb0a69fd3074bad077dc634bfe15f0f6b0a3011))
- Add endpoints for requesting infos for all users and updating a set of user information ([a656bd6](https://github.com/KomMonitor/data-management/commit/a656bd6d26dbf639eb97ac9b199b87eb16fdd515))
- Add PUT endpoint to update user infos and apply fixes ([421c0db](https://github.com/KomMonitor/data-management/commit/421c0dbe01ca8724d963077769bbe4aec75c5c60))
- Add pgAdmin Docker setup ([dacabdf](https://github.com/KomMonitor/data-management/commit/dacabdf0c951a44079918b045068fa3968edf915))
- Add changelogs for next version ([950744c](https://github.com/KomMonitor/data-management/commit/950744ca24a61966bdcb57e01e87bdfa41c10174))
- Add Keycloak group initialization for startup migration ([80c8afe](https://github.com/KomMonitor/data-management/commit/80c8afe7554e291ee7f0b12ee1a4c31ff667569d))
- Add delete operation for user info ([068c0b2](https://github.com/KomMonitor/data-management/commit/068c0b2463cd19ece14d9194c7e0899b6d605c25))
- Add precision property for indicators ([c013242](https://github.com/KomMonitor/data-management/commit/c0132427e039a92a464dbb3c2306c4d4fdba139b))
- Add setup for new precision column ([18d991a](https://github.com/KomMonitor/data-management/commit/18d991a4a67d77edad70caeccd001a1785d54ed3))
- Add regional reference value fix ([936c41c](https://github.com/KomMonitor/data-management/commit/936c41c449c2245d9dcf70d24e86595872f03b9f))

### Changed

- [maven-release-plugin] prepare for next development iteration ([3af0bf9](https://github.com/KomMonitor/data-management/commit/3af0bf9356e5d9f57679c542b0ae85bb060ec0d3))
- Update Keycloak version ([907ab2e](https://github.com/KomMonitor/data-management/commit/907ab2e282bfa0f8eb77a5fe6017b39a0c0dcbd8))
- Log error for feature building ([340b7d5](https://github.com/KomMonitor/data-management/commit/340b7d5b1fc796ef0e06f2371b1d2fbe4c251a27))
- Pin Eclipse Temurin image ([1c594b1](https://github.com/KomMonitor/data-management/commit/1c594b1d5c86e5f9f2df57306567a22eef5864e1))
- Introduce new fix RegionalReferenceValueEntity database entity class in order to allow automatic model generation without manual adjustments to generated classes ([d64c3d6](https://github.com/KomMonitor/data-management/commit/d64c3d6e68d546d35884dc695207cd8dbe411c15))
- Separate permission evaluation from token parsing ([3838b72](https://github.com/KomMonitor/data-management/commit/3838b725027e22dc0ade3fca80e4f4af67650ca1))
- Merge branch 'project/kme-va-2023' into feature/flexible-authinfoprovider ([a32d51b](https://github.com/KomMonitor/data-management/commit/a32d51b7994ffa05c96e6ab7c40e19dd75bda9e5))
- Separate permissin endpoints ([f851a7e](https://github.com/KomMonitor/data-management/commit/f851a7e467d304cc6e281e97c0c839c459bb59d2))
- Merge pull request #10 from KomMonitor/feature/kme-va-2023/permission-endpoints ([719cdb0](https://github.com/KomMonitor/data-management/commit/719cdb0c621d790694f3cc03702beac0623c7df0))
- Implement parsing group claim ([0126664](https://github.com/KomMonitor/data-management/commit/0126664a90ca25d9b6bd686b65d0f6b52dfe979d))
- Refactor RestrictedByRole -> Permission system ([cf2164a](https://github.com/KomMonitor/data-management/commit/cf2164a827215a1bade50aea9296060284961139))
- Merge remote-tracking branch 'origin/feature/kme-va-2023/permission-endpoints' into feature/kme-va-2023/roles-refactor ([62138a1](https://github.com/KomMonitor/data-management/commit/62138a1594bc196f96b0554814ac9dc46dd079ff))
- Refactor AuthProvider to use new Permissions ([b719f16](https://github.com/KomMonitor/data-management/commit/b719f16c9b31c4f951426048f94ac327d4acb773))
- Implement evaluation for different admin permissions ([56ee48c](https://github.com/KomMonitor/data-management/commit/56ee48cf278e764a380c8821b668e9999abd7e16))
- Distribute fine grained admin permissions check on REST endpoints ([1b8d281](https://github.com/KomMonitor/data-management/commit/1b8d281c1c3e1a79168ca9fa8c8ac896c69e1c9e))
- Enhance group based permission evaluation by admin checks ([2b1b893](https://github.com/KomMonitor/data-management/commit/2b1b893359000538a51e03ec96f2d3fc61fdc475))
- Enhance group based permission evaluation ([27e5b6e](https://github.com/KomMonitor/data-management/commit/27e5b6e10257b47eac374da089e12d0822ce38bc))
- Refine global admin checks ([807842e](https://github.com/KomMonitor/data-management/commit/807842e56eb7335b42f563fe7b73be6b01bd5208))
- Implement 'mandant'-concept into organizationalUnits ([b5e6b43](https://github.com/KomMonitor/data-management/commit/b5e6b432496d54472a141d267d83860154c8fd15))
- Merge branch 'feature/kme-va-2023/fine-grained-admin-roles' of https://github.com/KomMonitor/data-management into feature/kme-va-2023/fine-grained-admin-roles ([126a656](https://github.com/KomMonitor/data-management/commit/126a656061938adc53d05d9f7c86f011d7fb0fe4))
- Implement resource ownership handling ([4654100](https://github.com/KomMonitor/data-management/commit/46541004f1b75e17911831c091468b88e4a40456))
- Initiate resource admin group parsing ([a4f4065](https://github.com/KomMonitor/data-management/commit/a4f4065f2a038709516dff06cbd84b2a092c8e6d))
- Merge branch 'feature/kme-va-2023/ownership' into feature/kme-va-2023/fine-grained-admin-roles ([4e5eb6f](https://github.com/KomMonitor/data-management/commit/4e5eb6fe4f18149495f561a71620b834509e7ce1))
- Regenerate changed model and api classes for ownership ([174647f](https://github.com/KomMonitor/data-management/commit/174647f6b154fb352d64a73ec3b7a35c021ccfa5))
- Merge branch 'feature/kme-va-2023/fine-grained-admin-roles' into project/kme-va-2023 ([34a12e3](https://github.com/KomMonitor/data-management/commit/34a12e39a6d3205317b39f806d8e65569a2ebbfd))
- Refine permission evaluation ([45b7e07](https://github.com/KomMonitor/data-management/commit/45b7e07d851c26dd21ba10937095423fd58b260f))
- Refine exception handling for organizational unit manager ([e516877](https://github.com/KomMonitor/data-management/commit/e51687778e2ca7818cb5c0c6d81586b3f890a095))
- Allow setting child groups as root ([d6ad3da](https://github.com/KomMonitor/data-management/commit/d6ad3da42af45b25bfac15aa000a0d89309d6f2e))
- Implement setting Indicators per Spatial Unit to public ([1466791](https://github.com/KomMonitor/data-management/commit/14667916dd6f64f4f9a2239ff46897cae8ba973a))
- Refine permission and role handling ([22d3362](https://github.com/KomMonitor/data-management/commit/22d33626138fb02b2cb7af30774f8d077bf72060))
- Init Keycloak group creation ([215444d](https://github.com/KomMonitor/data-management/commit/215444d4c93020451087f184ae64530464cc53d6))
- Init role creation ([fcfb147](https://github.com/KomMonitor/data-management/commit/fcfb1470c3fa4f4cf9cbb09a804ef445f7227190))
- Implement policy creation ([c63baad](https://github.com/KomMonitor/data-management/commit/c63baad9c62fed4c398a589c7f290f1a94cd4226))
- Make Keycloak Admin CLI configurable ([2a569d8](https://github.com/KomMonitor/data-management/commit/2a569d85e99d0d78102f31a2ff83979f7fae183b))
- Update to latest keycloak-admin-client version ([47782b7](https://github.com/KomMonitor/data-management/commit/47782b71adb9afad4fc635b96c537ca380846da0))
- Implement Keycloak group and role creation ([13369fa](https://github.com/KomMonitor/data-management/commit/13369fa2e8c622b667b5683a3d772783f5228664))
- Implement group and role deletion ([4bb27ef](https://github.com/KomMonitor/data-management/commit/4bb27eff20163a3e5b3e4f694826b486dc7eef3e))
- Update Keycloak image ([45ef796](https://github.com/KomMonitor/data-management/commit/45ef7967a8c42a179854f7e56d2185f0ae59ae2f))
- Implement Keycloak group, role and policy updates ([aa8b5b5](https://github.com/KomMonitor/data-management/commit/aa8b5b5bb826bab146e3d226b39bc299ee54b294))
- Apply small fixes ([235b1c4](https://github.com/KomMonitor/data-management/commit/235b1c434f81ba56f4304bb67135047a039ebe15))
- Rename admin permission model class to admin roles ([6c6cdfa](https://github.com/KomMonitor/data-management/commit/6c6cdfa60eb454d66910661133736dc2c0ccfe88))
- Implement Keycloak and KomMonitor group referencing ([3f0b6ed](https://github.com/KomMonitor/data-management/commit/3f0b6edaee599bde20aa786b44fa6e65d0d073a2))
- Implement fetching group related roles form Keycloak ([22c2a5d](https://github.com/KomMonitor/data-management/commit/22c2a5d350bbf0e6f953e39d937fc02b5742b876))
- Refine Keycloak role fetching for groups ([66ce5d6](https://github.com/KomMonitor/data-management/commit/66ce5d683306b4ba502cfa6c441a2682372baec6))
- Implement endpoint to fetch role delegates for an organizational unit ([d55a8a8](https://github.com/KomMonitor/data-management/commit/d55a8a8097badab411bb571eb3238aa8a32a1135))
- Implement endpoint to fetch role delegates for an organizational unit ([bde2702](https://github.com/KomMonitor/data-management/commit/bde270272af7141cd105c849ff6ed5999d048b98))
- Merge branch 'feature/kme-va-2023/group-admin-roles' of https://github.com/KomMonitor/data-management into feature/kme-va-2023/group-admin-roles ([570e601](https://github.com/KomMonitor/data-management/commit/570e601f7a1a714305e6033c303898188ae3cc48))
- Implement update of admin role delegates ([6c95173](https://github.com/KomMonitor/data-management/commit/6c95173b319072766666f0515b2ce36e9ab71dee))
- Introduce new model class for admin role delegate updates ([746e0ef](https://github.com/KomMonitor/data-management/commit/746e0efdf4ac2d0525370a5e076735f3d12bff1b))
- Adapt group and role update to new attributes ([0484332](https://github.com/KomMonitor/data-management/commit/048433295df2e88b4c85021370aeda782ac0e9ed))
- Implement operation to sync OrganizationalUnits and Keycloak groups ([d09e276](https://github.com/KomMonitor/data-management/commit/d09e276cae4195ec4a099650a709ab206b85be4d))
- Restrict View on OrganizationalUnits to Mandant ([657e006](https://github.com/KomMonitor/data-management/commit/657e00600c2bc68067661de8812d7b66d361acf8))
- Require global admin permissions to create mandant ([dd82d6c](https://github.com/KomMonitor/data-management/commit/dd82d6c7b394b988b8be5f9c3d9cf5f49d7bcb94))
- Init support for i18n ([8475df7](https://github.com/KomMonitor/data-management/commit/8475df7879c97f244f5f5897b77a067a5cd839f3))
- Merge branch 'project/kme-va-2023' into master ([7f2d4b7](https://github.com/KomMonitor/data-management/commit/7f2d4b7ee3227be1d945fdadd55eb3aa6f8ae9c6))
- Merge branch 'merge/kme-va-2023' into develop ([ccfeaa8](https://github.com/KomMonitor/data-management/commit/ccfeaa8283de98bdb5cac0946fa7c15431b2c11c))
- Clean model generation ([f6f73d8](https://github.com/KomMonitor/data-management/commit/f6f73d8cc823d520d86f62de59c968388deea3f1))
- Rename join tables ([fe0e827](https://github.com/KomMonitor/data-management/commit/fe0e82731e1faa6a0f1cf094a7b23ce4da2b43dc))
- Mark initial database setup class as deprecated ([85ef1fd](https://github.com/KomMonitor/data-management/commit/85ef1fd39b4d3ec0a87e3a8dec3d326283486f56))
- Deactivate hbm2ddl auto mode for Docker setup ([9249eca](https://github.com/KomMonitor/data-management/commit/9249ecad885c2b9ce7c16d6d59fef8318f1dbc42))
- Set beta version ([a1e0f3c](https://github.com/KomMonitor/data-management/commit/a1e0f3cbf904207d0238bd548d6e900857ecdb8c))
- Merge branch 'develop' of https://github.com/KomMonitor/data-management into develop ([c7595a2](https://github.com/KomMonitor/data-management/commit/c7595a2c76a506299aa74aa93e64997098d5aea6))
- Merge branch 'develop' of https://github.com/KomMonitor/data-management into develop ([c9828a7](https://github.com/KomMonitor/data-management/commit/c9828a75374e6bfd260b79c4ded1904c70e0ac89))
- [maven-release-plugin] Update CHANGELOG.md ([84e1940](https://github.com/KomMonitor/data-management/commit/84e1940ec29c6154e5612fd2f8a39b6bb87ccb06))
- [maven-release-plugin] prepare release v5.0.0-beta.1 ([ccecc00](https://github.com/KomMonitor/data-management/commit/ccecc003cefb3deffdce8487163ff488b80523f1))
- [maven-release-plugin] prepare for next development iteration ([5bfcd51](https://github.com/KomMonitor/data-management/commit/5bfcd51ed458e5461dfef546481cecb505725bff))
- Update docker compose setup ([0aac1ba](https://github.com/KomMonitor/data-management/commit/0aac1badbb49e4a748245c82bd5a7fa890c3e99d))
- [maven-release-plugin] Update CHANGELOG.md ([1a2cfc1](https://github.com/KomMonitor/data-management/commit/1a2cfc10b091573c8c9f373400f72b98976f8509))
- [maven-release-plugin] prepare release v5.0.0-beta.2 ([0097a96](https://github.com/KomMonitor/data-management/commit/0097a960d7c17554a1be347b08c0af914017a8c4))
- [maven-release-plugin] prepare for next development iteration ([cfcaac7](https://github.com/KomMonitor/data-management/commit/cfcaac77283544cc7fcaa30e1f723b1b63011a2a))
- Implement public filter endpoints ([ae69261](https://github.com/KomMonitor/data-management/commit/ae6926168c6d99288f2467a4fac85c2228165af4))
- Merge branch 'fix/global-filter' ([95e3485](https://github.com/KomMonitor/data-management/commit/95e348577910484e0721222c5badad130bee4793))
- Set next beta version ([42a2059](https://github.com/KomMonitor/data-management/commit/42a2059dd892489848155291b85941394072897a))
- [maven-release-plugin] Update CHANGELOG.md ([5ffb9eb](https://github.com/KomMonitor/data-management/commit/5ffb9eb0f9abb7873307a2d253cf28dbeaec0686))
- [maven-release-plugin] Update CHANGELOG.md ([6952906](https://github.com/KomMonitor/data-management/commit/6952906c570fcde075893bd3160365ba903e132c))
- [maven-release-plugin] Update CHANGELOG.md ([78e46ef](https://github.com/KomMonitor/data-management/commit/78e46eff7ed7d0b19df0771ac088c5efb180cb8f))
- [maven-release-plugin] prepare for next development iteration ([6df659c](https://github.com/KomMonitor/data-management/commit/6df659cf70014321b658fc4ee448f856d7e59281))
- Updaet OAS spec ([5b12958](https://github.com/KomMonitor/data-management/commit/5b1295852c6c65c470b0d028df07ac25ff3a0484))
- Merge branch 'feature/user-favorites' into feature/v5/filters-and-favourites ([72dabb9](https://github.com/KomMonitor/data-management/commit/72dabb9b43eb8a6474ff2515a7f99db9d645f52e))
- Change Liquibase changeset authors ([fd2fdd0](https://github.com/KomMonitor/data-management/commit/fd2fdd0d673906d4f58b9d682136c2d2af8291c9))
- Refine liquibase changelogs ([0e0bf61](https://github.com/KomMonitor/data-management/commit/0e0bf6122457b3cee9d7d1b1cc59e1e21aa093b8))
- Restructure properties ([8dee2a3](https://github.com/KomMonitor/data-management/commit/8dee2a3e65799528c5cef2dbad3b25b4af3a64ae))
- [maven-release-plugin] Update CHANGELOG.md ([e4b8cfe](https://github.com/KomMonitor/data-management/commit/e4b8cfe6a6de7c05070cb32d29fcfa3732eccbeb))
- [maven-release-plugin] prepare release v5.0.0-beta.3 ([4f6fc03](https://github.com/KomMonitor/data-management/commit/4f6fc03d07ff8545178b23c6af3bc4862fe47bab))
- [maven-release-plugin] prepare for next development iteration ([831aed8](https://github.com/KomMonitor/data-management/commit/831aed878be2a0c9ac0e8c84669320aa66d5b6cf))
- Merge branch 'develop' into feature/v5/filters-and-favourites ([2cc5021](https://github.com/KomMonitor/data-management/commit/2cc5021cfb1d05d0241d6ec775b04b870cdcb704))
- [maven-release-plugin] Update CHANGELOG.md ([e9c6121](https://github.com/KomMonitor/data-management/commit/e9c612176868cc3453d01360a35ae93f1ac85d88))
- [maven-release-plugin] prepare release v4.1.0-beta.2 ([ed94be9](https://github.com/KomMonitor/data-management/commit/ed94be990a391b97a08019e79f99c7044720f442))
- [maven-release-plugin] prepare for next development iteration ([a8652f8](https://github.com/KomMonitor/data-management/commit/a8652f88c4bc8c33f9f046e3e2aadc02e26b359c))
- Merge commit '068c0b2463cd19ece14d9194c7e0899b6d605c25' into feature/v5/filters-and-favourites ([3da764d](https://github.com/KomMonitor/data-management/commit/3da764ddc8c509ce84eecb923238e4163b5e5035))
- Improve initial data migration setup ([668241e](https://github.com/KomMonitor/data-management/commit/668241e311331243ac390edc62a3d39f805f0f22))
- [maven-release-plugin] Update CHANGELOG.md ([2ebca23](https://github.com/KomMonitor/data-management/commit/2ebca2379188a0fa26be7a1af2269dae3f1268dd))
- [maven-release-plugin] prepare release v5.0.0-beta.4 ([831b82c](https://github.com/KomMonitor/data-management/commit/831b82c5048273c87162539db7e17a6f902d0c0d))
- [maven-release-plugin] prepare for next development iteration ([c0c0426](https://github.com/KomMonitor/data-management/commit/c0c0426bdcea5c3faea9abced027e096f4419396))
- Merge branch 'develop' into feature/v5/filters-and-favourites ([ba1a26b](https://github.com/KomMonitor/data-management/commit/ba1a26b744b5d00ef87d9cec06c2db8f3a95e263))
- [maven-release-plugin] Update CHANGELOG.md ([83739a2](https://github.com/KomMonitor/data-management/commit/83739a278f7ed0192c242e5f54c80798b731df2e))
- [maven-release-plugin] prepare release v4.1.0-beta.3 ([a745d42](https://github.com/KomMonitor/data-management/commit/a745d425ce46b70fb787b385a1f57f69c4797172))
- [maven-release-plugin] prepare for next development iteration ([b47f0b7](https://github.com/KomMonitor/data-management/commit/b47f0b776f0f7a049be91acb41d0f63bdb332d59))
- [maven-release-plugin] Update CHANGELOG.md ([2945b4e](https://github.com/KomMonitor/data-management/commit/2945b4e293497db2a272da44044776bdf8b4ea44))
- [maven-release-plugin] prepare release v4.1.0-beta.4 ([b70d317](https://github.com/KomMonitor/data-management/commit/b70d3170742a4c6e8edaed1ffc5765e4e47b230d))
- [maven-release-plugin] prepare for next development iteration ([db38e8c](https://github.com/KomMonitor/data-management/commit/db38e8cfe5f7f6aa32aa996a40a9edce9c7dbff6))
- Raise cache actions version ([7357716](https://github.com/KomMonitor/data-management/commit/7357716b1425ca8aaa2c6073969bf7f3d488eeb4))
- [maven-release-plugin] Update CHANGELOG.md ([52dfc57](https://github.com/KomMonitor/data-management/commit/52dfc5706a417acf490b8cbb9725aff5948d1be0))
- [maven-release-plugin] prepare release v4.1.0 ([895e98d](https://github.com/KomMonitor/data-management/commit/895e98df50067e55250c0ebdb283afde18090689))

### Fixed

- Fix automatic model regeneration from api spec (some methods seemed to be renamed manually causing failing compilation after model regeneration) ([fe420d5](https://github.com/KomMonitor/data-management/commit/fe420d568101d28c603b9d558142ff92b694353d))
- Fix permission evaluation for permission update endpoints ([79c0357](https://github.com/KomMonitor/data-management/commit/79c03578d53ba72e745fc74caa5d93ade62a3a99))
- Fix ownership handling ([77931e5](https://github.com/KomMonitor/data-management/commit/77931e50f5b102ea8adb86cdbed202adc128ab69))
- Fix permission evaluation ([bd6d620](https://github.com/KomMonitor/data-management/commit/bd6d62035e8475d4075b6970c4f3b1937cfcf16f))
- Fix NullPointerException when trying to store parent group reference ([340f798](https://github.com/KomMonitor/data-management/commit/340f798e03dbf88b4ff675e3a91346a1d4170f71))
- Fix JWT group claim parsing ([4fbfe64](https://github.com/KomMonitor/data-management/commit/4fbfe645f6f07c32b97912fb521066d2e7c74bca))
- Fix visibility of public resources for authenticated users ([6449131](https://github.com/KomMonitor/data-management/commit/6449131cd2edb385c9660182230b20313ffb902a))
- Fix rollback on failed POST /organizationalUnits ([2d064a1](https://github.com/KomMonitor/data-management/commit/2d064a1f344aecf8d8fc5137d21830ad79b96cda))
- Fix typo ([65b338b](https://github.com/KomMonitor/data-management/commit/65b338baea56e8007fc31e0af661f8e90b256b72))
- Fix API operations ([c236dc1](https://github.com/KomMonitor/data-management/commit/c236dc162695cc8732462fd4c86a9ae8d948b709))
- Fix method name ([cc3e833](https://github.com/KomMonitor/data-management/commit/cc3e8333250d95d8f3d59f7d041816104200bb1d))
- Fix API definition of regionalReferenceValues (NULLABLE items were causing problems) ([3777fa5](https://github.com/KomMonitor/data-management/commit/3777fa5587251555430419e49532e03e98237cd3))
- Fix import ([3fbcd94](https://github.com/KomMonitor/data-management/commit/3fbcd942ecb8dd0594559ead80eb4af776ad5b5e))
- Fix favourite update ([de330e7](https://github.com/KomMonitor/data-management/commit/de330e7f506e804f2fcc5ad3594d5c0ef25ba5ee))
- Fix precision type to be nullable ([3ec1726](https://github.com/KomMonitor/data-management/commit/3ec1726a126d3d4dffdcccbf2f8949cc761a9888))

### Removed

- Remove unused interface methods ([4626dea](https://github.com/KomMonitor/data-management/commit/4626dea394ab701d4cf293f07c27039a5a8f7e5c))
- Remove permissions parameter from metadata update model types ([c4ea159](https://github.com/KomMonitor/data-management/commit/c4ea159b8fe5b872f32e883f34822179b4e33021))
- Remove unused public role property ([ce080d4](https://github.com/KomMonitor/data-management/commit/ce080d41d525c1489f9530ac83de1a9fe2825a69))

## [4.0.1]
>  5 Jun 2024

### Changed

- [maven-release-plugin] Update CHANGELOG.md ([33e29c2](https://github.com/KomMonitor/data-management/commit/33e29c2250a0aaabdc5e3ec88be9194db938c1ef))
- [maven-release-plugin] prepare release v4.0.1 ([aeaab4f](https://github.com/KomMonitor/data-management/commit/aeaab4f1d26de68334d9f636bf50d1d9fb79c399))

### Fixed

- Fix erroneous data model updates and deletion of old relic tables ([a0cd3a6](https://github.com/KomMonitor/data-management/commit/a0cd3a6aea8f0267a1c77b142e92ee39f1ea36a8))

## [4.0.0]
> 28 May 2024

### Changed

- [maven-release-plugin] prepare for next development iteration ([8012787](https://github.com/KomMonitor/data-management/commit/80127870a52502375902da43432563910773de37))
- [maven-release-plugin] Update CHANGELOG.md ([05dc5e6](https://github.com/KomMonitor/data-management/commit/05dc5e61170305f65c04f133ab982aeecb59cc9a))
- [maven-release-plugin] prepare release v4.0.0 ([3e2b459](https://github.com/KomMonitor/data-management/commit/3e2b459e23809b9e468fd357907977a44fe2503e))
- [maven-release-plugin] prepare for next development iteration ([185c5d3](https://github.com/KomMonitor/data-management/commit/185c5d3d2a4b5bb5876c27728cb74e2ccf67b0b1))

## [3.4.1]
> 30 Apr 2024

### Changed

- [maven-release-plugin] prepare for next development iteration ([5a9d3f6](https://github.com/KomMonitor/data-management/commit/5a9d3f6f8c8c73d4e1503704a7461c1b2b08d8b1))
- [maven-release-plugin] Update CHANGELOG.md ([fecd190](https://github.com/KomMonitor/data-management/commit/fecd1904a90829cb5b5ff7bddcf1f1c4fc042e98))
- [maven-release-plugin] Update CHANGELOG.md ([9ae8250](https://github.com/KomMonitor/data-management/commit/9ae8250edbf5a7535081ee235807edf46e7419cc))

### Fixed

- Fix missing AnnotationParameter ([df30096](https://github.com/KomMonitor/data-management/commit/df30096299d7a731a57939bfcad5f2cb8aee8169))

## [3.4.0]
> 24 Apr 2024

### Changed

- [maven-release-plugin] prepare for next development iteration ([ef40155](https://github.com/KomMonitor/data-management/commit/ef4015517de2ca679f89aadb847de02554ada00c))
- Implement regional reference values ([c1adf27](https://github.com/KomMonitor/data-management/commit/c1adf2742e951b201c63a12f3bf947fd8c423361))
- Implement poi marker text functionality ([7989b1d](https://github.com/KomMonitor/data-management/commit/7989b1d6fe0f72e8b6d7dad848633a02e3f9e56f))
- [maven-release-plugin] Update CHANGELOG.md ([bf48a3c](https://github.com/KomMonitor/data-management/commit/bf48a3c2e58928f5c432d94705e478dc524f356c))
- [maven-release-plugin] Update CHANGELOG.md ([6366dc2](https://github.com/KomMonitor/data-management/commit/6366dc2a3404caee925783b891450aa4b6cc3863))
- [maven-release-plugin] prepare release v3.4.0 ([de466de](https://github.com/KomMonitor/data-management/commit/de466de102e5ccabbfdf2d6302435e6f88a0110c))

## [3.3.1]
> 21 Apr 2024

### Changed

- [maven-release-plugin] prepare for next development iteration ([ef5e0b9](https://github.com/KomMonitor/data-management/commit/ef5e0b9907aa626f5ce972037d6133637fc726cb))
- [maven-release-plugin] Update CHANGELOG.md ([b23343c](https://github.com/KomMonitor/data-management/commit/b23343c51ec134d80c97ce2862c83798de14710d))
- [maven-release-plugin] prepare release v3.3.1 ([6bfc133](https://github.com/KomMonitor/data-management/commit/6bfc13347bdc51197c602029b567f3af2b901110))

### Fixed

- Fix new defaultclassificationmapping table generation ([982595f](https://github.com/KomMonitor/data-management/commit/982595f58a56ac6694e2089005a25c9788d3f67c))

## [3.3.0]
> 10 Apr 2024

### Changed

- [maven-release-plugin] prepare for next development iteration ([d17cbcf](https://github.com/KomMonitor/data-management/commit/d17cbcfa1f5b805249a82bc6f2e1e74095a75723))
- Implement custom indicator classification including regional defaults ([fb5062e](https://github.com/KomMonitor/data-management/commit/fb5062efcb87ce160170695efd128591f36d04e8))
- [maven-release-plugin] Update CHANGELOG.md ([b67e70e](https://github.com/KomMonitor/data-management/commit/b67e70e0a7c5cf700f1ec2c702ca631ff955086e))
- [maven-release-plugin] prepare release v3.3.0 ([b75e4e9](https://github.com/KomMonitor/data-management/commit/b75e4e9be3b0544d2e4790b1c205dc0417c6d719))

## [3.2.1]
> 12 Feb 2024

### Changed

- [maven-release-plugin] prepare for next development iteration ([a0c2982](https://github.com/KomMonitor/data-management/commit/a0c29827b57787e8fd433d3f33e319f57ba592d5))
- Merge branch 'develop' ([9501406](https://github.com/KomMonitor/data-management/commit/950140649fb65891de7fb7a5247fd537c6eabe7c))
- [maven-release-plugin] Update CHANGELOG.md ([b0d1fe6](https://github.com/KomMonitor/data-management/commit/b0d1fe6b1ee514bddd1c70b5dd66bc9a89585d80))
- [maven-release-plugin] prepare release v3.2.1 ([9af4259](https://github.com/KomMonitor/data-management/commit/9af4259b9dd4b20c3148bfc8f7f8a762c097f824))
- [maven-release-plugin] prepare for next development iteration ([3809de4](https://github.com/KomMonitor/data-management/commit/3809de46039ebff36acb7f8b135e34c6d20614ab))
- Merge branch 'develop' ([7be8aa7](https://github.com/KomMonitor/data-management/commit/7be8aa792c1da1ec6829eed39adfb284d0afe6e2))
- Revert SNAPSHOT version ([b8f5713](https://github.com/KomMonitor/data-management/commit/b8f5713b81c825f557d8f3671b03c54d5c6e4d37))
- [maven-release-plugin] Update CHANGELOG.md ([9faafed](https://github.com/KomMonitor/data-management/commit/9faafed69f41c6679e1bde5f7c253e67632589ca))
- [maven-release-plugin] prepare release v3.2.1 ([944d504](https://github.com/KomMonitor/data-management/commit/944d504c5da29578324aa27018168a605e877374))

### Fixed

- Fix NULL POINTER EXCEPTION bug on outlineWidth ([78aac59](https://github.com/KomMonitor/data-management/commit/78aac5973e3bbc465476b6a1953369d356a1d8ed))
- Fix missing outline width handling ([7cefbc3](https://github.com/KomMonitor/data-management/commit/7cefbc3a7fc69cd1070895709cab12b8e5b7c7fe))

## [3.2.0]
>  8 Feb 2024

### Changed

- Merge commit '329992a38fc5078f8f992251388c51523256d970' ([efb05fd](https://github.com/KomMonitor/data-management/commit/efb05fd856207851e924920dc0e5ea0209c67072))
- [maven-release-plugin] prepare for next development iteration ([c82ee73](https://github.com/KomMonitor/data-management/commit/c82ee73ce4f677491ea65ecd01d414099cd909cf))
- Update model classes according the latest OAS schema ([fa58788](https://github.com/KomMonitor/data-management/commit/fa587886946eeef9bcda1a4fd6ab344ef0a1c8fb))
- Regenerate model class according to updated spec definition ([577f638](https://github.com/KomMonitor/data-management/commit/577f638b70c6d2b132ce63f080b01f01bdfcc3a4))
- Implement spatial unit outline functionality in spec and code ([852d64c](https://github.com/KomMonitor/data-management/commit/852d64c3a32456d340bc8dc66e7486476fadf4fa))
- [maven-release-plugin] Update CHANGELOG.md ([e354b1c](https://github.com/KomMonitor/data-management/commit/e354b1c85c25cd7cae38f8aacfd5cf2dfd72a4dc))
- [maven-release-plugin] prepare release v3.2.0 ([23642ef](https://github.com/KomMonitor/data-management/commit/23642ef19cacefe12cd8d7bf7e60584deb218fc1))

## [3.1.0]
> 19 Jan 2024

### Added

- Add Spring Boot 3 and Springdoc dependencies ([92261ce](https://github.com/KomMonitor/data-management/commit/92261ce4dc714e4943b4d5cf86f3ac04d51e9853))
- Add latest mdoel classes ([44c0688](https://github.com/KomMonitor/data-management/commit/44c0688c46f8ff93285b407c2fed99f282a63a7f))
- Add SpringDoc config ([dbf60b1](https://github.com/KomMonitor/data-management/commit/dbf60b1e0f16b9f09e5ade191bcff668a36d205a))
- Add Spring security config ([7c1213a](https://github.com/KomMonitor/data-management/commit/7c1213a32fe0fcaa636d2e67530500ed166f4714))
- Add AuthenticationProvider for JwtTokens ([2ebb44e](https://github.com/KomMonitor/data-management/commit/2ebb44ea420b74c384f4a0447639a88c2127bff0))
- Add request rule for public endpoints ([f887a40](https://github.com/KomMonitor/data-management/commit/f887a4004bf9990d8c177710dc1488bed87b5321))
- Add application/json as response type for editing endpoints ([a1253f2](https://github.com/KomMonitor/data-management/commit/a1253f2b5297b759979df33220dd8d43469b8a20))
- Add ignore file for OpenAPI generator ([04eefd3](https://github.com/KomMonitor/data-management/commit/04eefd362db486a0c1c0cb32153edabe160334ad))
- Add handling for PK clashing 'fid' feature property ([75ee9bf](https://github.com/KomMonitor/data-management/commit/75ee9bf4d96bbb2fd8b3e7e54c11f9ef6740e969))

### Changed

- Merge commit 'a5497606dc1b696cd08a541607b4b49348bc0106' ([fe36701](https://github.com/KomMonitor/data-management/commit/fe36701b7d7166bb48ee771513476bd1b8791cd6))
- [maven-release-plugin] prepare for next development iteration ([de939e2](https://github.com/KomMonitor/data-management/commit/de939e2f3e6d8b24a6215043cd5f3ba8ac99f6ae))
- Move old model and API classes to legacy package ([6f7dccc](https://github.com/KomMonitor/data-management/commit/6f7dccc088464be10e52fe6ba45759bf44b7509b))
- Generate model and API classes based on Spring Boot 3 and with Springdoc annotations ([6113b7b](https://github.com/KomMonitor/data-management/commit/6113b7bd055425b7fdd56a1d70d1ddd3b51a9f49))
- Migrate AccessController ([a188596](https://github.com/KomMonitor/data-management/commit/a188596532b35a61fb24c2e30031d3820e1d0fab))
- Migrate GeoresourcesController ([86a433f](https://github.com/KomMonitor/data-management/commit/86a433fdd4aea5333d4db76e6a59e408516724de))
- Migrate georesource API endpoints ([c39ced4](https://github.com/KomMonitor/data-management/commit/c39ced46e07bc225390f776401db44ceba575f02))
- Migrate process scripts API endpoints ([b458215](https://github.com/KomMonitor/data-management/commit/b4582155946e0bdbda66f5be6fc8962a6bb9e3d6))
- Migrate SpatialUnit API endpoints ([1171ade](https://github.com/KomMonitor/data-management/commit/1171ade6e8ab127fd834f4c39650902dedb1eecf))
- Migrate Indicator API endpoints ([2cef891](https://github.com/KomMonitor/data-management/commit/2cef89106bce6b082f7e4a8516cc01683cf2262a))
- Migrate Topic API endpoints ([9405374](https://github.com/KomMonitor/data-management/commit/940537433654297131709827b457adb49b8a402e))
- Migrate to jakarta.persistence ([a3fb0c5](https://github.com/KomMonitor/data-management/commit/a3fb0c5c83a3a0eeaee3c6d0f9b9873d6a915b4a))
- Apply severeal migrations ([490ba45](https://github.com/KomMonitor/data-management/commit/490ba45c66f1bcccf91b5193c67bdb09ac74288d))
- Migrate to Spring security ([8a3da55](https://github.com/KomMonitor/data-management/commit/8a3da553ac1b9655feed9938729594687ee0f581))
- Migrate from deprecated EnableGlobalMethodSecurity to EnableMethodSecurity ([0c067a9](https://github.com/KomMonitor/data-management/commit/0c067a950363ca0426554e8de371a85e5b7f5147))
- Refine Auth provider ([12ed1e3](https://github.com/KomMonitor/data-management/commit/12ed1e337db862f8e270c77bca0a0e709f565639))
- Clean deps ([e52b885](https://github.com/KomMonitor/data-management/commit/e52b885ba96af3fc172ccc5ae836cc459fa8b595))
- Clean up properties files ([d10b6ce](https://github.com/KomMonitor/data-management/commit/d10b6ce1ecf32c041f97ef4379770a60185f9013))
- [maven-release-plugin] Update CHANGELOG.md ([3129bfe](https://github.com/KomMonitor/data-management/commit/3129bfe44a36e5bb1dbdd19fb423e3d31b94bed6))
- [maven-release-plugin] prepare release v3.1.0-beta.1 ([cdf9f75](https://github.com/KomMonitor/data-management/commit/cdf9f753a41646cd00fd950a39b5aefe2211f14c))
- [maven-release-plugin] prepare for next development iteration ([df90951](https://github.com/KomMonitor/data-management/commit/df909517d51f6f88271486b6402c6c8a5dd9edfa))
- Use latest Spring Boot version and clean deps management ([670a8c7](https://github.com/KomMonitor/data-management/commit/670a8c74a469ee10c56981e09264c4b9838c722c))
- Switch to using AnnotationParameterNameDiscoverer for Spring Security method parameters ([d74a65f](https://github.com/KomMonitor/data-management/commit/d74a65fe2d22f5ca9642f3500578e888122f8895))
- [maven-release-plugin] Update CHANGELOG.md ([e3054bf](https://github.com/KomMonitor/data-management/commit/e3054bfa9b7dead787a3cd5c93a175dadccce0f3))
- [maven-release-plugin] prepare release v3.1.0-beta.2 ([3881a9a](https://github.com/KomMonitor/data-management/commit/3881a9aed14a60f57cb10cfc923c7ea6f8a5fe27))
- [maven-release-plugin] prepare for next development iteration ([ce00e3f](https://github.com/KomMonitor/data-management/commit/ce00e3f188f5038bf5df0b6eb6f7c961166ef14f))
- [maven-release-plugin] Update CHANGELOG.md ([95d91a7](https://github.com/KomMonitor/data-management/commit/95d91a7a659c71e8a2586ac09a05c0206f21d0d1))
- [maven-release-plugin] prepare release v3.1.0-beta.3 ([7df6927](https://github.com/KomMonitor/data-management/commit/7df6927238fd5f3fdb9aa0ac8326197e95e15692))
- [maven-release-plugin] prepare for next development iteration ([737fca0](https://github.com/KomMonitor/data-management/commit/737fca00e8040c90cf40f207b2240d5f328e7e1e))
- [maven-release-plugin] Update CHANGELOG.md ([0f89241](https://github.com/KomMonitor/data-management/commit/0f8924196758adff0e20822255936b675fa7c8bf))
- [maven-release-plugin] prepare release v3.1.0-beta.4 ([1ab57fc](https://github.com/KomMonitor/data-management/commit/1ab57fc7c37bbe0bef107647b1a365a3d3f9dd39))
- [maven-release-plugin] prepare for next development iteration ([f5b25e5](https://github.com/KomMonitor/data-management/commit/f5b25e5b4bf2426028dd1d3d1d2d440d7ff221fa))
- [maven-release-plugin] Update CHANGELOG.md ([bef67f3](https://github.com/KomMonitor/data-management/commit/bef67f36ce31c94c1c972f506031cbfee0c06675))
- [maven-release-plugin] prepare release v3.1.0 ([329992a](https://github.com/KomMonitor/data-management/commit/329992a38fc5078f8f992251388c51523256d970))

### Fixed

- Fix entity persistence annotations ([7ee81cd](https://github.com/KomMonitor/data-management/commit/7ee81cde28961cdc095d786c0de27cfdb3a9b64c))
- Fix home controller redirect ([050f79a](https://github.com/KomMonitor/data-management/commit/050f79aad262bf4062b4df46e2f6f6e185af2940))
- Fix subpath for public controllers ([bda32ba](https://github.com/KomMonitor/data-management/commit/bda32bae7f94f824936ad2dc9777cf0ff6a954e8))
- Fix ordering of API controller parameters ([0ee047c](https://github.com/KomMonitor/data-management/commit/0ee047c12586b6724d57c8cef165f213b307ee48))
- Fix Hibernate dialect config and enable controller sorting ([7cecc22](https://github.com/KomMonitor/data-management/commit/7cecc22f82611ba2023205d057b79cd8a4be0d69))
- Fix PreAuthorize method parameter referencing ([2c1d345](https://github.com/KomMonitor/data-management/commit/2c1d345dd1c1b6901be62ebf6e0498b4302924b7))

### Removed

- Remove legacy API classes ([ac3c39b](https://github.com/KomMonitor/data-management/commit/ac3c39b4822f4c6d0a6212443c1956d882db3149))
- Remove legacy model classes ([10eb3c4](https://github.com/KomMonitor/data-management/commit/10eb3c40826ae8e7dabd25e5f8cd62fd76d34dd7))

## [3.0.0]
> 12 Sep 2023

### Added

- Add CVE scan to build action ([ea73bab](https://github.com/KomMonitor/data-management/commit/ea73bab0f7bf67085edcda3325b7eaf9a05ea8de))

### Changed

- [maven-release-plugin] prepare for next development iteration ([7764281](https://github.com/KomMonitor/data-management/commit/77642816cf0bb4201b4dc5f14d21309d1f5e27eb))
- Update README.md - remove geoserver secret ([a4b5a8c](https://github.com/KomMonitor/data-management/commit/a4b5a8cc03f82fa301f16a7a0e9fcde8204fc0df))
- Update docker-compose.yml - remove geoserver secret ([2a6bdae](https://github.com/KomMonitor/data-management/commit/2a6bdae9f0b7952186e2706873d6bc51fa2ad4ff))
- Raise dependencies ([da83f84](https://github.com/KomMonitor/data-management/commit/da83f84dc1cc681bc6aa40a2d0cab5efd17a65d2))
- Use Eclipse Temurin base Docker image ([b82f349](https://github.com/KomMonitor/data-management/commit/b82f349fc00ee3ac81a0d32becc578060a3786f2))
- Set next major release dev version ([ecc40e8](https://github.com/KomMonitor/data-management/commit/ecc40e8d963943e44c5992a77af42b2f582677b2))
- [maven-release-plugin] Update CHANGELOG.md ([b28a1dc](https://github.com/KomMonitor/data-management/commit/b28a1dc8bee4abaffc8aefe8183abfd3016ef886))
- [maven-release-plugin] prepare release v3.0.0 ([a549760](https://github.com/KomMonitor/data-management/commit/a5497606dc1b696cd08a541607b4b49348bc0106))

### Fixed

- Fix trivy scan action ([9d391d1](https://github.com/KomMonitor/data-management/commit/9d391d12591bafda3fbae51a23bfe46459d54f9b))

### Removed

- Remove dev action trigger ([5e53964](https://github.com/KomMonitor/data-management/commit/5e539640becc4fcf104b720f3c7ac82bb730c22e))

## [2.1.8]
> 20 Mar 2023

### Changed

- [maven-release-plugin] prepare for next development iteration ([98a4f90](https://github.com/KomMonitor/data-management/commit/98a4f9022a931eb34fc278e046ef33f99289888a))
- Allow process-scripts endpoints to all authenticated users from any organization with publisher rights; fixes #8 ([05dee68](https://github.com/KomMonitor/data-management/commit/05dee68066a655994156a079969f1287a1f411b6))
- [maven-release-plugin] Update CHANGELOG.md ([1685077](https://github.com/KomMonitor/data-management/commit/168507764ffca0b7b71137d0c30f80ff5cef2fa1))
- [maven-release-plugin] prepare release v2.1.8 ([4220a72](https://github.com/KomMonitor/data-management/commit/4220a72e648e2495b2ddc44d4270e2c75a2a6b9b))

## [2.1.7]
> 17 Mar 2023

### Changed

- Prepare for next development iteration ([2f220b1](https://github.com/KomMonitor/data-management/commit/2f220b1805c1d8ffb02727d2f360566f4c7685db))
- [maven-release-plugin] Update CHANGELOG.md ([9fb2286](https://github.com/KomMonitor/data-management/commit/9fb2286f3579c48d1eaa2a375713ad83fed15213))
- [maven-release-plugin] prepare release v2.1.7 ([1c07d89](https://github.com/KomMonitor/data-management/commit/1c07d89caf2a42ed86db201899c3809f9b3a97ed))

### Fixed

- Fix failing access permission check for updateIndicatorDisplayOrder method as it requires a different solution to check permissions. fixes #7 ([ad8dd7d](https://github.com/KomMonitor/data-management/commit/ad8dd7d88aeda24354bacdc664a3f32e2e167ae8))

## [2.1.6]
>  3 Mar 2023

### Added

- Add support for host configuration for Swagger-UI ([6747ec6](https://github.com/KomMonitor/data-management/commit/6747ec688adf36b34358dec11511cf9068d725b3))
- Add Docker Compose setup for Keycloak and DB ([3d2d30b](https://github.com/KomMonitor/data-management/commit/3d2d30b068015b1d54ea98956889fa95d145ff39))

### Changed

- [maven-release-plugin] prepare for next development iteration ([2f63f8d](https://github.com/KomMonitor/data-management/commit/2f63f8de942b98f64ddff7e691399986a3adef6b))
- Upgrade swagger deps to prevent default type parsing warnings ([c52b469](https://github.com/KomMonitor/data-management/commit/c52b469818ca8eda727537c48a87e56c47d3cbe6))
- Adjust gitignore ([ca73a80](https://github.com/KomMonitor/data-management/commit/ca73a80612e4fc294872a42cb3eb7ba94ceb1d57))
- [maven-release-plugin] Update CHANGELOG.md ([548550a](https://github.com/KomMonitor/data-management/commit/548550a7c21f1d4f1cc5c903513c805b2b80342d))
- [maven-release-plugin] Update CHANGELOG.md ([899f71f](https://github.com/KomMonitor/data-management/commit/899f71f06497bf5b341a00b5bc34c7e01e275e12))
- [maven-release-plugin] prepare release v2.1.6 ([d690d40](https://github.com/KomMonitor/data-management/commit/d690d407de8729a4e021b78f69c60dd747a8f936))

## [2.1.5]
>  2 Mar 2023

### Changed

- [maven-release-plugin] prepare for next development iteration ([0e56a50](https://github.com/KomMonitor/data-management/commit/0e56a5024063dab1fd2e5da61b11df205c0731cb))
- Allow indicator null value transmission in single feature indicator update ([6527c3b](https://github.com/KomMonitor/data-management/commit/6527c3b7cb2c23c67efc3a77070a5aa17cb0a1e2))
- [maven-release-plugin] Update CHANGELOG.md ([a36d2fd](https://github.com/KomMonitor/data-management/commit/a36d2fd6ae06d04ee2b83fad10fee62d5772231f))
- [maven-release-plugin] prepare release v2.1.5 ([3a66761](https://github.com/KomMonitor/data-management/commit/3a667613b1c580b0444607acb304acdddd23093f))

## [2.1.4]
> 21 Nov 2022

### Changed

- [maven-release-plugin] prepare for next development iteration ([540aa3c](https://github.com/KomMonitor/data-management/commit/540aa3c7ab9ed0402c59741c893ee337f8610906))
- [maven-release-plugin] Update CHANGELOG.md ([f0f6e64](https://github.com/KomMonitor/data-management/commit/f0f6e64f4e20750f3cc9b3f030f50269c001d7ab))
- [maven-release-plugin] prepare release v2.1.4 ([e37c1d8](https://github.com/KomMonitor/data-management/commit/e37c1d8beddff44cee481b17629f800aebc22bf0))

### Fixed

- Fix renaming of spatial units by also renaming the joined spatial unit metadata of affected indicators and recreating all database views ([8253b74](https://github.com/KomMonitor/data-management/commit/8253b74976f027348c31d4fbf0aecd9984605d60))

## [2.1.3]
> 21 Nov 2022

### Added

- Add functionality to rename spatial units and keep their hierarchy consistent ([e72bb41](https://github.com/KomMonitor/data-management/commit/e72bb417fc0c3032a5e601b670972d7f2787b744))

### Changed

- [maven-release-plugin] prepare for next development iteration ([622fd2b](https://github.com/KomMonitor/data-management/commit/622fd2b444badd8382eaa42ce2479e4846a3060f))
- [maven-release-plugin] Update CHANGELOG.md ([1822794](https://github.com/KomMonitor/data-management/commit/182279462f5489b214a6854f5bdd517c91e814f4))
- [maven-release-plugin] prepare release v2.1.3 ([94f291d](https://github.com/KomMonitor/data-management/commit/94f291d68b909088a43727878c9e52204270eb99))

## [2.1.2]
>  7 Nov 2022

### Changed

- [maven-release-plugin] prepare for next development iteration ([bf3fc46](https://github.com/KomMonitor/data-management/commit/bf3fc46ecffbbfae3879845dbfd52fb980c21b77))
- Bum keycloak-adapter version ([aa32d57](https://github.com/KomMonitor/data-management/commit/aa32d57d3630949167f75324efb011e460268e9f))
- [maven-release-plugin] Update CHANGELOG.md ([364fee7](https://github.com/KomMonitor/data-management/commit/364fee7204fa031e6ba28bb9799f7131519f0c0f))
- [maven-release-plugin] prepare release v2.1.2 ([153e31a](https://github.com/KomMonitor/data-management/commit/153e31a2b7f37e73c2b18b07e00b50aa2d73c848))

## [2.1.1]
>  7 Nov 2022

### Changed

- [maven-release-plugin] prepare for next development iteration ([ef93bc2](https://github.com/KomMonitor/data-management/commit/ef93bc2c82fbe01d9386d8f40ea49c5def63f588))
- Bump keycloak-adapter version ([2651379](https://github.com/KomMonitor/data-management/commit/265137914b3f58b0a1c7dba00e24d6d556450fcc))
- Bump postgres dependency ([f084856](https://github.com/KomMonitor/data-management/commit/f084856632d73b10431655f4b7f007097ffe4589))
- Merge branch 'develop' ([73a65c7](https://github.com/KomMonitor/data-management/commit/73a65c7eb5a6f29265aa58c2c6e1d4112103bc12))
- Adopt default auth server url to changed keycloak requirements ([1a7220b](https://github.com/KomMonitor/data-management/commit/1a7220b86d994aea69821e4ca0abbab4ebfa3178))
- [maven-release-plugin] Update CHANGELOG.md ([e84abdf](https://github.com/KomMonitor/data-management/commit/e84abdfdabfd7ee2d32bb79937d5ff68f79eb789))
- [maven-release-plugin] Update CHANGELOG.md ([19efa89](https://github.com/KomMonitor/data-management/commit/19efa89e079f9905b0d79e62eb7aa550426aeadb))
- [maven-release-plugin] prepare release v2.1.1 ([aebd728](https://github.com/KomMonitor/data-management/commit/aebd7281c7eb991d900dae1cb568d30226b1dd5f))

### Fixed

- Fix false null/empty values for indicator and georesource references within indicatorMapper ([be84993](https://github.com/KomMonitor/data-management/commit/be84993734849a720b1403126b1595157304a202))

## [2.1.0]
> 11 Aug 2022

### Changed

- [maven-release-plugin] prepare for next development iteration ([75d264b](https://github.com/KomMonitor/data-management/commit/75d264b4767f47b797fb9155d9e9af8b83b29c3c))
- Improve performance for fetching all indicator metadata ([872a580](https://github.com/KomMonitor/data-management/commit/872a5804543333c2e430106cd23e14f4cfb5e941))
- [maven-release-plugin] Update CHANGELOG.md ([6c14cee](https://github.com/KomMonitor/data-management/commit/6c14cee17730b7dbf4a592ae18b5fa752147c008))
- [maven-release-plugin] prepare release v2.1.0 ([c97175d](https://github.com/KomMonitor/data-management/commit/c97175d19590e4a84d1bedddf1a80f67770cd298))

### Fixed

- Fix exemplar docker-compose env variables ([90f1908](https://github.com/KomMonitor/data-management/commit/90f190825a73583008e2cab40d3ee08fdb929524))

## [2.0.0]
> 24 Jul 2022

### Added

- Add explicit string type setting during feature schema initialization for database for properties ID and NAME ([bb5d901](https://github.com/KomMonitor/data-management/commit/bb5d9012da71e4b098cb3c753341c1d4a82207cd))

### Changed

- [maven-release-plugin] prepare for next development iteration ([4fbb83a](https://github.com/KomMonitor/data-management/commit/4fbb83ad922a504f0747c228a3fb6157b512c1fb))
- Merge branch '52n-private/develop' into 52n-private/access-merge ([565c15b](https://github.com/KomMonitor/data-management/commit/565c15b53ad71428a57658d9cef005c5c40179b6))
- Implement new georesource API endpoints to get/delete/update single database records ([2a906e9](https://github.com/KomMonitor/data-management/commit/2a906e9fc235a64098177f70f2580d62800aefe5))
- Merge branch 'develop' into 52n-private/georesource_admin ([1297046](https://github.com/KomMonitor/data-management/commit/1297046b95c2941f80cec3deb4248d43c3f62280))
- Implement CRUD operations on spatial unit database feature record entries ([1babe40](https://github.com/KomMonitor/data-management/commit/1babe406b776447636413578bdf0647bead144d6))
- Implement CRUD operations for single indicator database records ([5e5dbf9](https://github.com/KomMonitor/data-management/commit/5e5dbf917a918c4cc072463c1ab087fa8b8923c7))
- Merge branch '52n-private/georesource_admin' into 52n-private/access-develop-merge-admin ([068bd1e](https://github.com/KomMonitor/data-management/commit/068bd1ea02d02b7194af907d5863a1d1e100b6bf))
- Merge branch 'feature/extended-access-control' of https://github.com/52North/kommonitor-data-management_private-fork into feature/extended-access-control ([30e425d](https://github.com/KomMonitor/data-management/commit/30e425db30518aef9d15d5f89bf793d2b7051a84))
- Merge branch '52n-private/extended-access-control' into 52n-private/access-develop-merge-admin ([cf329d7](https://github.com/KomMonitor/data-management/commit/cf329d788feac50f40a739d7992fca40ea72fc13))
- Set delete single resource records API restrictions to any auth user with editor rights ([5ecb321](https://github.com/KomMonitor/data-management/commit/5ecb321da8d044ade9bf0e4706f4072579ae523f))
- For feature ID value make sure that schema endpoint may evaluate ID property as Integer if only numeric integer values are present ([017684e](https://github.com/KomMonitor/data-management/commit/017684e79a3a203eb4f461fa622a9bc206e31705))
- Adjust role based access of update and some delete endpoints. set rights to editor as they operate on feature edits ([ec97db3](https://github.com/KomMonitor/data-management/commit/ec97db338e9d12619468e802b7b69791f66d199b))
- Allow spatial unit features and indicator timestamp to have the exact same start date ([3642f5a](https://github.com/KomMonitor/data-management/commit/3642f5a23cdd7cd553d73703e17a8e7b9b0605ed))
- CASCADE DROP when clearing spatial unit feature table in order to resolve conflict with depending indicator views ([8b9d1c0](https://github.com/KomMonitor/data-management/commit/8b9d1c0ec5d1299fdf81177035c50d45b0bc4697))
- Ensure running order of initial application listeners executed after startup of management component ([173dd8c](https://github.com/KomMonitor/data-management/commit/173dd8c359fa886c2d57054b7c41b23ecb24ec8a))
- Reintroduce roleName as optional property to automatically upgrade old datamodel roles to new datamodel organizations and roles. see next commits ([62fb6a3](https://github.com/KomMonitor/data-management/commit/62fb6a393cd477976338bffb017096046fe5551a))
- Implement an automatic role upgrade to new access control data model based on old role name ([6cf84d4](https://github.com/KomMonitor/data-management/commit/6cf84d4b748d4e789213e293df581735ef6ed0fe))
- [maven-release-plugin] Update CHANGELOG.md ([18ca50e](https://github.com/KomMonitor/data-management/commit/18ca50e54c5fd71590d58b5575ce587c404cf1e2))
- [maven-release-plugin] prepare release v2.0.0-beta ([bfd9be4](https://github.com/KomMonitor/data-management/commit/bfd9be48e670bced4a27a99009d8f8e269ee9ef4))
- [maven-release-plugin] prepare for next development iteration ([b863fff](https://github.com/KomMonitor/data-management/commit/b863fffadcf71f4ba25a21059f4e1df4eb1503e5))
- [maven-release-plugin] Update CHANGELOG.md ([6527ba9](https://github.com/KomMonitor/data-management/commit/6527ba9a5f4e50d606a0ba5c18b2f11b75cf8a54))
- [maven-release-plugin] prepare release v2.0.0 ([d1ee491](https://github.com/KomMonitor/data-management/commit/d1ee491e873322ac2d574b1aee53c333769bccec))

### Fixed

- Fix spelling mistake and rename update database record function for spatial datasets ([d87e92c](https://github.com/KomMonitor/data-management/commit/d87e92c9498b4eba5847fb14df57a92aa47ba0b1))
- Fix public permission evaluation ([c05dbcf](https://github.com/KomMonitor/data-management/commit/c05dbcf75fad55d7bbe1ea04111e5cc4bad6407a))
- Fix schema retrieval ([895a3d6](https://github.com/KomMonitor/data-management/commit/895a3d6ced78834cc6bdb9ba0d7c5743d3ae97d9))
- Fix automatic role upgrade. first set organization and permission on old roles first in order to successfully retrieve them from database and then replace them by new roles ([4acef86](https://github.com/KomMonitor/data-management/commit/4acef860029cb1039fa64711eb79d5f462c5ad32))
- Fix a bug where on new databases roles entity was created with notNull constraint on rolename (currently important for auto-upgrade of v1 database) ([f701304](https://github.com/KomMonitor/data-management/commit/f7013045471552629c0759449121c786ce77bb95))
- Fix a bug, that crashed startup on new databases where old v1 admin name does not exist ([b421410](https://github.com/KomMonitor/data-management/commit/b421410db138e0e651fb84e6aa0806d345fec0e0))

### Removed

- Remove the none role permission level as it is not explicitly used and is irretating within client admin view ([2d74d2f](https://github.com/KomMonitor/data-management/commit/2d74d2f888fad99b0c9e0aab2032efb2d3939688))
- Remove relic initial topics setup as topics shall be created by users themselves ([337f05f](https://github.com/KomMonitor/data-management/commit/337f05f6a7e05e5a6264f51a32a8e9ff45f38d68))
- Remove relic privileges and users tables on startup as they were never used ([35d28fe](https://github.com/KomMonitor/data-management/commit/35d28fe8002a06642c683a4df641acf6c8ceb3b2))

## [1.2.2]
>  7 Feb 2022

### Added

- Add missing consideration of config parameter for initial indicator view recreation ([e10be07](https://github.com/KomMonitor/data-management/commit/e10be0751353ab4efb303e1fd9f2b2dd9f56250a))

### Changed

- [maven-release-plugin] prepare for next development iteration ([80263a5](https://github.com/KomMonitor/data-management/commit/80263a58d7bbb92103712684249d691795984326))
- Bump log4j version to 2.17.0 ([abb3736](https://github.com/KomMonitor/data-management/commit/abb3736bb7774f9a0bab4df7b3aea2bb0cd60fe0))
- Change url for geoSolutions repository to https://... ([55fff08](https://github.com/KomMonitor/data-management/commit/55fff08410a594672801f4ff49c712e4e56e268b))
- Merge pull request #2 from KomMonitor/temp__maven_3.8.1_http_fix ([1abec0b](https://github.com/KomMonitor/data-management/commit/1abec0bb1fe652efbf240f65697a05ce26ed14ae))
- Refine indicator view definition in order to include all extra spatial unit properties as well, also implement a service that forces recreation of all views on startup ([fb42fd4](https://github.com/KomMonitor/data-management/commit/fb42fd4fc84d3d953da94cab661dece65fe91f89))
- Bump log4j to 2.17.1 ([3d1070d](https://github.com/KomMonitor/data-management/commit/3d1070d066f703a81824c7dd152653dc50962df5))
- [maven-release-plugin] Update CHANGELOG.md ([8a02ae1](https://github.com/KomMonitor/data-management/commit/8a02ae1a8c763fadf4638fc9995a1f122fa1d259))
- [maven-release-plugin] prepare release v1.2.2 ([d4255fa](https://github.com/KomMonitor/data-management/commit/d4255faf0b4c4daec4b74c33cb2f4b9af0aaccf9))

## [1.2.1]
> 17 Dec 2021

### Added

- Add new datatabse last modification timestamp management for each resource type ([bb50fbe](https://github.com/KomMonitor/data-management/commit/bb50fbe128654edd6c4d402e2a54145f63cd7780))
- Add permission check to most methods ([b10104d](https://github.com/KomMonitor/data-management/commit/b10104d31f7c17d6559d562e984f18fa2ee6a5cf))
- Add further custom authorization methods ([85b22c5](https://github.com/KomMonitor/data-management/commit/85b22c5cb32b07cb696a1835fe9103ff212a455d))
- Add unique constraint for organizational unit names ([5ebb77f](https://github.com/KomMonitor/data-management/commit/5ebb77f842f8531d4724b1821eb6347e59d31d2f))
- Add permission evaluation rules ([dd74274](https://github.com/KomMonitor/data-management/commit/dd74274a5493a19fd9b6c9a2ca4061b9c6b3f559))
- Add bean property injection for public role ([4aff631](https://github.com/KomMonitor/data-management/commit/4aff63122ec6007c3a3befe925e41cc9f3649edd))
- Add extra auth URL property for authentication via swagger ([96db021](https://github.com/KomMonitor/data-management/commit/96db0212e1460b099a8823cb72212b2e4ded9123))
- Add effective permission evaluation ([e0d7c74](https://github.com/KomMonitor/data-management/commit/e0d7c743eb62f065c948d389f0cc88050a6ab6db))
- Add permission request endpoint for georessources ([bd007d6](https://github.com/KomMonitor/data-management/commit/bd007d65288e9c7df2bcef586595078497054f16))
- Add permission request endpoint for spatial units ([50d8845](https://github.com/KomMonitor/data-management/commit/50d88453a86a7b80be0bdeb05606afad0de0c5ef))
- Add permission request endpoints for indicators ([cfab6f2](https://github.com/KomMonitor/data-management/commit/cfab6f26d3103d45215f7465bae904b20d03bcc9))
- Add list of user permissions to dataset outputs ([68c1814](https://github.com/KomMonitor/data-management/commit/68c1814355ac3fb838b8ebef9c488038801c8bb1))
- Add missing properties ([074ed56](https://github.com/KomMonitor/data-management/commit/074ed56fa927674227c39d38614c3fad99aba146))

### Changed

- [maven-release-plugin] prepare for next development iteration ([2285445](https://github.com/KomMonitor/data-management/commit/228544599172d9b36dd5289774247821dbb6c2fd))
- Initial draft of new access-control concept using permission levels ([172c110](https://github.com/KomMonitor/data-management/commit/172c1109ebf9114bd354b7e6a8332e8cd38b487e))
- Change to use Realm Roles by default ([caaea38](https://github.com/KomMonitor/data-management/commit/caaea387830c2872dd774a31261c24f37ef0ac9a))
- Split role into organizationalUnit + Permission ([28af2de](https://github.com/KomMonitor/data-management/commit/28af2de0490fadec6bb6007c887e83183c6ce66d))
- Implement custom security method ([3fd570a](https://github.com/KomMonitor/data-management/commit/3fd570aee7c71aad16db80a7de8a18b7aa75d396))
- Change admin role check from client to realm ([3ea1cca](https://github.com/KomMonitor/data-management/commit/3ea1cca5d9677422a8089bfc9fa0f0c9c09f8ba6))
- Refactor default roles to use new access-control schema ([f08ee3a](https://github.com/KomMonitor/data-management/commit/f08ee3aa30926dad09fe37701c87bbdd9520ffad))
- Cleanup permission definition ([90d640f](https://github.com/KomMonitor/data-management/commit/90d640fb805a7f865f9774ed216d7dcf113a61e8))
- Prevent default organizationalUnits from being deleted ([54485a5](https://github.com/KomMonitor/data-management/commit/54485a5f53d38a331f87baa1d6d464f20f1c5773))
- Adjust security constraints ([251ac97](https://github.com/KomMonitor/data-management/commit/251ac97a24802d588a43da63218b064d98f1d37c))
- Improve permission evaluation and add fail fast ([eb9ac55](https://github.com/KomMonitor/data-management/commit/eb9ac55897b50b668ca878f1fc1438663f4f1eb0))
- Adjust permission evaluation ([a4953e0](https://github.com/KomMonitor/data-management/commit/a4953e0a903b437471da288b24f478c204fc7539))
- Adjust filtering for public georesources ([f508e10](https://github.com/KomMonitor/data-management/commit/f508e101b0e380cd9c42dca6a568ad49ccef422c))
- Adjust filtering for spatial units and indicators ([978f497](https://github.com/KomMonitor/data-management/commit/978f497fd11d9c01c980d435399428ab0a04fd74))
- Refactor access-control endpoint to align with web-client requirements ([167d9d5](https://github.com/KomMonitor/data-management/commit/167d9d5c0203c858d23479bded9b9b9283107597))
- Refactor last-modification to use new access-control ([3fb38f6](https://github.com/KomMonitor/data-management/commit/3fb38f625ecca278889e1de2f17308ffd3516224))
- Increase default required permissionLevel on access-control ([062d96f](https://github.com/KomMonitor/data-management/commit/062d96fdb09500abbd6fae75f4ecbde6fb07157a))
- Make API return 200 OK instead of 201 CREATED ([0a5bf01](https://github.com/KomMonitor/data-management/commit/0a5bf01b06a55d7bdf4c2686b84bb0ed72c94bd1))
- Reduce needed access rights for organizationalUnits. ([c7cdca8](https://github.com/KomMonitor/data-management/commit/c7cdca8a564de264bf3064f42e4c5a7b7a5e864e))
- Adjust initial database model updates due to extended access control ([da9b472](https://github.com/KomMonitor/data-management/commit/da9b472579b407c82f48dfd7aa411544bdba514e))
- Override log4j version to fix critical security issue (although log4j is actually not used) ([c473b3a](https://github.com/KomMonitor/data-management/commit/c473b3a6250ec582a0234e4e48eb25fbc9ee8df9))
- Increase log4j version to 2.16 ([a24988e](https://github.com/KomMonitor/data-management/commit/a24988ef30ab1a0739983e02739b795c062ffbaf))
- Bump spring version to 2.3.5.RELEASE ([e749e28](https://github.com/KomMonitor/data-management/commit/e749e28a21f9845b11839fe6cbf2ba356e1bbb52))
- Bump spring-boot-starter-parent and hibernate versions ([406c5e4](https://github.com/KomMonitor/data-management/commit/406c5e4aae54ca9bc5b4071ef2103c55700794b4))
- [maven-release-plugin] Update CHANGELOG.md ([bdb249f](https://github.com/KomMonitor/data-management/commit/bdb249fd2e2e18357365548341173207d633e22c))
- [maven-release-plugin] prepare release v1.2.1 ([4de5b92](https://github.com/KomMonitor/data-management/commit/4de5b92d2959b29c7127a30928ecee34ff6d12ac))

### Fixed

- Fix API path ([416e1a5](https://github.com/KomMonitor/data-management/commit/416e1a58da649fa8e9c4bd601e8b3e2d2ee31d36))
- Fix problem when creating new protected resources. problem was that any set roles would prevent the return of created metadata due to query permission ([4f3e331](https://github.com/KomMonitor/data-management/commit/4f3e3314d83c71da68ee0d26df65ca41dab45d4d))
- Fix warnings in pom.xml ([cfd3a78](https://github.com/KomMonitor/data-management/commit/cfd3a781a94353bc4b072b48b2a03a5a9bb4b82f))
- Fix missing annotations on implemented methods ([663f4b8](https://github.com/KomMonitor/data-management/commit/663f4b84860357bcf7fc4eb458b27bf6999415d9))
- Fix missing refactor on administrator name + outdated regex for role names ([7da248e](https://github.com/KomMonitor/data-management/commit/7da248e172cdb08a9d59815bc79f703f7604033c))
- Fix incorrect properties in docker profile ([0ec3fa0](https://github.com/KomMonitor/data-management/commit/0ec3fa08b1eb9f5d8e78eda7a1c52022329cab29))
- Fix typo + checkstyle ([abc6a8c](https://github.com/KomMonitor/data-management/commit/abc6a8c8c08699239462f28981249b97ca9de28b))
- Fix missing example values for numeric types ([d5e69ac](https://github.com/KomMonitor/data-management/commit/d5e69ac0e53d6a1b30648f9f0a5e0ee979973500))
- Fix NPE on adding organizationalUnit ([ca09d2f](https://github.com/KomMonitor/data-management/commit/ca09d2fdbb6a382924d1757695fc4192f4cb061d))
- Fix user permission evaluation and handle exceptional no found permissions ([7ae01dc](https://github.com/KomMonitor/data-management/commit/7ae01dcc745b1c905985fce4853bae69def6cc3f))

### Removed

- Remove unnecessary newlines ([5594c37](https://github.com/KomMonitor/data-management/commit/5594c374b3c9a1a6d97a77b560b0915b728a4fa2))
- Remove unused function + formatting ([6a5e17a](https://github.com/KomMonitor/data-management/commit/6a5e17a42c26db685eabebf2ea6a2c9a09e713d3))

## [1.2.0]
>  7 Sep 2021

### Changed

- [maven-release-plugin] prepare for next development iteration ([24c1b39](https://github.com/KomMonitor/data-management/commit/24c1b39829494e2e122bff43fa5065291b677c79))
- Changed return type of POST ADD methods; they now return the created metadata object on success ([5221e0d](https://github.com/KomMonitor/data-management/commit/5221e0dd00babbbafd764d079d0525d9b04c34af))
- When deleting features and/or dropping columns run SQL "VACUUM FULL" on database table to reclaim disk space and really remove the columns instead of just hiding them ([bda429c](https://github.com/KomMonitor/data-management/commit/bda429c9ebd86ac128952abec18cfc3b20213b24))
- Rename management app file ([78e0f86](https://github.com/KomMonitor/data-management/commit/78e0f864388243a33e858e249ab9a02a7455cb95))
- Allow spatial units and georesources to be updated partially ([8aa53cd](https://github.com/KomMonitor/data-management/commit/8aa53cd667b59949ef303b8389c677a39c0eb230))
- Implement schema endpoint to retrieve schema information about georesource guessed from actual data ([bb90b58](https://github.com/KomMonitor/data-management/commit/bb90b5804101ac7392285d4300b5bedb597a6dd1))
- Implement new endpoints to retrieve georesource features without geometry - hence only property array ([4a8714e](https://github.com/KomMonitor/data-management/commit/4a8714eb2ccf5440691f88e82b947ce9b97d2d60))
- Change endpoint paths ([e2250b4](https://github.com/KomMonitor/data-management/commit/e2250b43984046039228380eabe21b275826257c))
- Improve handling of numeric georesource schema properties. ([2543f0d](https://github.com/KomMonitor/data-management/commit/2543f0d3ba8fdcc44dc1344f3df1b28dc55d21e5))
- Change data type parsing order in schema request. check for integer before double ([ff2f0d8](https://github.com/KomMonitor/data-management/commit/ff2f0d8b6cd3f62cd885706c6e4378c92d8c14d7))
- Adjust maven repositories for dependencies ([f287dc6](https://github.com/KomMonitor/data-management/commit/f287dc678bb1cecd4bbe008a2d1e52145c2bed91))
- [maven-release-plugin] Update CHANGELOG.md ([eda7a51](https://github.com/KomMonitor/data-management/commit/eda7a519663dfcf06ae7f43b1cb73d0a344d9935))
- [maven-release-plugin] prepare release 1.2.0 ([43f1f8c](https://github.com/KomMonitor/data-management/commit/43f1f8cd3403199843ebcbc90a16aeb8b70dd095))

### Fixed

- Fix 1600 column dilemma when deleting features from feature table by rewriting the whole table after feature and column deletion ([e3648d1](https://github.com/KomMonitor/data-management/commit/e3648d100c908b1f9091e747bb52abacbcc88ffa))
- Fixed bug when adding new process script. set target indicator metadata entity ([e5153d4](https://github.com/KomMonitor/data-management/commit/e5153d479358913e7f9dafc4682fa36719b1aa2b))
- Fix problem when deleting all features from spatial unit table. recreate affected indicator views to ensure that linked indicator data can still be retrieved ([8900100](https://github.com/KomMonitor/data-management/commit/89001000bd66597ee8bc5e941200fdc828f22a30))

## [1.1.0]
> 12 May 2021

### Changed

- [maven-release-plugin] prepare for next development iteration ([cd87f1f](https://github.com/KomMonitor/data-management/commit/cd87f1f5443b5e24e5b603f099695d6de3b02cdd))
- Improve spatial feature integration process by retyping incoming feature collections first and then perform all other operations. Thus we save time to later update periodOfValidity as additional operation ([7857489](https://github.com/KomMonitor/data-management/commit/785748944cf953914b31b4cb2d3c86bb1d192d7d))
- [maven-release-plugin] Update CHANGELOG.md ([8e33b22](https://github.com/KomMonitor/data-management/commit/8e33b228dd8dfc2c5e104da5ef158f6cd1f48a04))
- [maven-release-plugin] prepare release 1.1.0 ([9171835](https://github.com/KomMonitor/data-management/commit/91718356783d491f7cb17806e4072e4b8e42d3d7))

### Fixed

- Fix insertion of new spatial resources that do not have an end date ([8d6d9f6](https://github.com/KomMonitor/data-management/commit/8d6d9f65b546731a0c448a6eb6fac94cd5a737d6))

## [1.0.0]
> 12 May 2021

### Added

- Add README.md ([b1bbd40](https://github.com/KomMonitor/data-management/commit/b1bbd40cf303269787af7293221b6a847fc85325))
- Add logic on addTopic request to check if topicName already exists. ([8900159](https://github.com/KomMonitor/data-management/commit/89001591b097b72c381e435d768dff5d596a86d2))
- Add spring security dependency and configure it (right now, every request is still permitted by anonymous users, will be changed later) ([a40dfd5](https://github.com/KomMonitor/data-management/commit/a40dfd5189538175b9ce80b6b8c48e9f8ffc02a0))
- Add simple implementation of users, which will be improved next ([f24d4b0](https://github.com/KomMonitor/data-management/commit/f24d4b0acf78d55a9d15dc9cb8cf890f28f21e56))
- Add spatial units skeleton classes without content ([b1eef1a](https://github.com/KomMonitor/data-management/commit/b1eef1a0c31d7f7ff9c951e94bfc624b9708dcb4))
- Add another dependency for postGis datastore ([78f3609](https://github.com/KomMonitor/data-management/commit/78f3609f1734062ee70a1b84905c38d9c85939f1))
- Add config for logback. enable logging to rolling file and console. files are stored in project folder logs/, but will not be committed ([a37fc7a](https://github.com/KomMonitor/data-management/commit/a37fc7ae948f3570193839d32a88415f580a0b7c))
- Add resourceType to method interface ([0602c90](https://github.com/KomMonitor/data-management/commit/0602c902109a1ed4d22bbda353ab5b4d1a54b369))
- Add new property lastUpdate to allow admins to set lastUpdate value externally ([0472366](https://github.com/KomMonitor/data-management/commit/047236650fed63a1659cd2e42976dd0500f8054f))
- Add implementation to fetch validityPeriod from featureTable ([a278955](https://github.com/KomMonitor/data-management/commit/a27895548b7cd92ed778c28ae834af6b0e84fa99))
- Add implementation of getFeaturesByDate ([de5f375](https://github.com/KomMonitor/data-management/commit/de5f375b5014daf0ed0988bfbd42b606bc8a0bbc))
- Add test for fromDB2GeoJSON ([5966a36](https://github.com/KomMonitor/data-management/commit/5966a3621ecebdc357e8e4c217fc77c935086517))
- Add missing class ([62c2569](https://github.com/KomMonitor/data-management/commit/62c25694835c9bc49360c733c1d291ea39e0a461))
- Add property to hold the table name of the view that combines indicator values and the geometry of the spatial unit ([f035fed](https://github.com/KomMonitor/data-management/commit/f035fed1e21405fe2ce885a17a4ddccd862b5f2d))
- Add draft for implementation of createIndicatorView ([72bc1e0](https://github.com/KomMonitor/data-management/commit/72bc1e06820144c09d23a1ef6c8b37dfe49f6fc6))
- Add implementation of APIControllers for indicators and georesources. Also minor fixes in spatialUnitController ([ff5042c](https://github.com/KomMonitor/data-management/commit/ff5042cb90c60dd11ecc49191fef97a011f92d6b))
- Add new class TopicHelper to hve static reference to topicsRepository ([86ee818](https://github.com/KomMonitor/data-management/commit/86ee818b41ad0c880c09bbbba61ce7343bf4a6f0))
- Add implementation draft for IndicatorManager ([c64631f](https://github.com/KomMonitor/data-management/commit/c64631f04d1998b15c4bf968729a23c317379512))
- Add georesourceRefRepo ([0fbc3ac](https://github.com/KomMonitor/data-management/commit/0fbc3acbbce6ef54c901d3d80f3980146057cb3a))
- Add mapper classes ([bf2a7d9](https://github.com/KomMonitor/data-management/commit/bf2a7d92b846467c1cd2016012a94e664615d70a))
- Add method draft, bu comment out again as this function has low priority ([fdd51c7](https://github.com/KomMonitor/data-management/commit/fdd51c78a9f863f8b8af4e34cc08701e01ddd246))
- Add implementation using geotools for getIndicatorFeatures ([db3c583](https://github.com/KomMonitor/data-management/commit/db3c583ace00d6ed8e3e60b8f38679c3eedd6095))
- Add method comment ([13cacab](https://github.com/KomMonitor/data-management/commit/13cacab8fb24257079000330df0be0e6ef2fe5ec))
- Add implementation draft (empty classes and filled entities) for process scripts ([2a389c5](https://github.com/KomMonitor/data-management/commit/2a389c55d6697599760d47a7cf4868d18362f4be))
- Add initial setup of topics for kommonitor ([579ddf0](https://github.com/KomMonitor/data-management/commit/579ddf04b389c1b52e1565c52563631454023cad))
- Add first draft for implementing OGC service management ([28e9b04](https://github.com/KomMonitor/data-management/commit/28e9b046c244e06785dac632693e75e28f820135))
- Add first simple implementation of unpublishing OGC services and fetching web service URLs ([6d31d61](https://github.com/KomMonitor/data-management/commit/6d31d61f8c756b077ac009ea385249a76bf962dd))
- Add a config flag to serialize LocalDates as JSON format "yyy-mm-dd" ([fc1caab](https://github.com/KomMonitor/data-management/commit/fc1caab1ebddf29cd0a72109c9a4940753ddc8e1))
- Add id to SpatialUnitsOverviewType ([727ae8a](https://github.com/KomMonitor/data-management/commit/727ae8a6e74acc67437c825bc3c88be1d79c6d53))
- Add REST endpoints for scripts taking the scriptId as input parameter. Implementation is equal to endpoints that take indicatorId as input ([aca04bf](https://github.com/KomMonitor/data-management/commit/aca04bfcf7a9ed9ca0a946dda892788a99f1aaf6))
- Add missing property ([2d1b8aa](https://github.com/KomMonitor/data-management/commit/2d1b8aa50a15af5b7f7b51f9a1474a3b3c944786))
- Add missing save statement to persist indicatorSpatialUnit entry and also adjust deletion of indicator tables ([91731ed](https://github.com/KomMonitor/data-management/commit/91731eddb38f0d48ca33bee9f960fc7df94d5f43))
- Add check if there are any indicatorValues for spatialUnits at all. If not, then certain values cannot be set. ([295ef2c](https://github.com/KomMonitor/data-management/commit/295ef2c363fda1b7367e7277ca368687f7220b8f))
- Add exceptions if a creation process on geoserver fails. ([9c4b4af](https://github.com/KomMonitor/data-management/commit/9c4b4afb57a684192ea38c7ae6006612dd1d0c81))
- Add column type and length explicitly ([c88bf03](https://github.com/KomMonitor/data-management/commit/c88bf038231014ad7cc78948e2e4754a6345091c))
- Add custom network to enable better testing with other kommonitor services ([6970f1a](https://github.com/KomMonitor/data-management/commit/6970f1ac381a12a49b73d34c118e8bd63583e740))
- Add control over number of decimals for GeoJSON output ([bd53004](https://github.com/KomMonitor/data-management/commit/bd5300435af38481f2df148c3bbf50af97edacc3))
- Add a date prefix for timeseries column name. To prevent WFS issues with leading numbers of property names, we introduce this text-based prefix. ([c597736](https://github.com/KomMonitor/data-management/commit/c5977368c56acd006897822134058f2499962a14))
- Add human readable title to OGC service publishing ([54838b3](https://github.com/KomMonitor/data-management/commit/54838b353e650fafdb6b9abf9d1bcf0604bdb579))
- Add check for false indicator input values ([7ce8680](https://github.com/KomMonitor/data-management/commit/7ce8680b816518e99e25da4a63ff13933b1ba55e))
- Add missing javax persistance mappings ([99ed2c3](https://github.com/KomMonitor/data-management/commit/99ed2c31c4cf4cf69f28307c278ff1ac9d1f1134))
- Add library to use colorBrewer from geotools ([d6dee09](https://github.com/KomMonitor/data-management/commit/d6dee09dd408cdb60fd1d638c3fbf88c4b54c0cb))
- Add a method to dispose a dataStore ([f1a79fe](https://github.com/KomMonitor/data-management/commit/f1a79fe6467948009c935ff93f83efe7cc0f02e7))
- Add property colorBrewerSchemeName to DefaultClassificationMappingType in order to indicate on which colorScheme the colors are chosen ([65985d2](https://github.com/KomMonitor/data-management/commit/65985d2c5598d47d00c98006c19ef9943cb6b12b))
- Add Content-Type header to response for geoJson responses. Necessary to correctly encode and transfer german umlauts. ([2fa8d4f](https://github.com/KomMonitor/data-management/commit/2fa8d4fa32a55f92f2912a75847de89715d42e24))
- Add a usage comment and set properties although they are not necessary ([79864f6](https://github.com/KomMonitor/data-management/commit/79864f609157aaa3fee487ad41afed82eeabafd0))
- Add two missing indicator metadata parameters (lowestSpatialUnitForComputation and indicatorType (STATUS, DYNAMIC)) ([c4ea1a4](https://github.com/KomMonitor/data-management/commit/c4ea1a4550fbcce2d2d0ef2f6af1d36522e1ffb5))
- Add info for georesources whether isPOI ([4876c73](https://github.com/KomMonitor/data-management/commit/4876c732705e4c3997ee7b07ebfc93d8e8937492))
- Add some log info and ignore accept header on GET spatial units metadata ([cfc3d6e](https://github.com/KomMonitor/data-management/commit/cfc3d6eb37b2ed71c61345fce219d3d8cbc955aa))
- Add initial info about licensing stuff ([dd97c9a](https://github.com/KomMonitor/data-management/commit/dd97c9aa7447baa4d7e5e8cca569f10b118d155a))
- Add more structure and content to README - more will follow ([a4dc0f6](https://github.com/KomMonitor/data-management/commit/a4dc0f60cedea2a47dc0017b090dde06ff62d374))
- Add more information to README ([78c4993](https://github.com/KomMonitor/data-management/commit/78c499367d503edaba9000ede59dd5d01df09537))
- Add deployment details ([58c929d](https://github.com/KomMonitor/data-management/commit/58c929de405a0616290f381ed1630baf932ef4e4))
- Add table of contents and also replace HTML tags with markdown syntax ([4af0d8f](https://github.com/KomMonitor/data-management/commit/4af0d8f6baf8466bd5e712ec36f6a303b2bb66be))
- Add Java language info for code blocks ([d555433](https://github.com/KomMonitor/data-management/commit/d555433095fe3591808e212794f913459ee8507b))
- Add missing assignment ([ca971f4](https://github.com/KomMonitor/data-management/commit/ca971f4ac8065fe46d998bb6da33dcb563bb9781))
- Add missing .getValue() method when fecthing properties from features ([41e66d9](https://github.com/KomMonitor/data-management/commit/41e66d9f4f6842c434109dfbb6d1051d1191e105))
- Add a local helper script that modifies existing databases and helps to create indicator value tabes and view ([9f4cccb](https://github.com/KomMonitor/data-management/commit/9f4cccb950f303e91327265fd7a7ff88f3dc1e1d))
- Add try catch finally blocks around each JDBC connection to cleanup on errors ([380ecf0](https://github.com/KomMonitor/data-management/commit/380ecf0119731fc32c60adf083b407fde3e7278b))
- Add some user guide docs - especially concerning request order and required GeoJSON schema information for data integration ([50f3859](https://github.com/KomMonitor/data-management/commit/50f38599a3cfd78db63b3d95827f1c24f1457dac))
- Add missing implementation for added metadata elements for georesources and spatial units ([913e594](https://github.com/KomMonitor/data-management/commit/913e594cdd4fdc09ea8ddac87741a29d98b606cb))
- Add and implement "delete indicator by spatial unit id" ([7601be1](https://github.com/KomMonitor/data-management/commit/7601be1f15fb786167c125a050731446dec1314a))
- Add missing components for prior commit ([12e994d](https://github.com/KomMonitor/data-management/commit/12e994d4704880313bbc576c952a351c28a23910))
- Add a deletAll when resetting periodsOfValidityMetadata ([e2d41b1](https://github.com/KomMonitor/data-management/commit/e2d41b121d3f92281e6b21164b737a2699405b2c))
- Add impl draft for topic data model changes --> enable topic hierarchy (must be tested though) ([34f3a18](https://github.com/KomMonitor/data-management/commit/34f3a1880c157e86fe18202001de26b82af991bf))
- Add a PUT operation to edit topics ([63e97ae](https://github.com/KomMonitor/data-management/commit/63e97aee06ecda871f04b1528f73248b90aea2fd))
- Add missing delete subTopic from repo statement ([6aea4c3](https://github.com/KomMonitor/data-management/commit/6aea4c3ea6993499221fd610ff2629cfb82a8f3a))
- Add topic id to TopicInputType ([881e03a](https://github.com/KomMonitor/data-management/commit/881e03a355f9b1982b851b15a1f1e4474ed7e8c4))
- Add Spring security dependency ([802a3f9](https://github.com/KomMonitor/data-management/commit/802a3f9f813527b3159ec0bba4a6458c330c7a74))
- Add date/time parsing from ISO8601 string to LocalDate and LocalDateTime, else return null. In SpatialFeatureDatabaseHandler try to parse input date properties - if cannot be parsed continue with null and make use of global date property request settings. Fix #3 ([06bfdd0](https://github.com/KomMonitor/data-management/commit/06bfdd0da547d1c374cffc8822f5d63e118917c7))
- Add checks if submitted indicatorValues array is != null and has at least one element ([2009dc3](https://github.com/KomMonitor/data-management/commit/2009dc3c6e941796eb31198af211cce75e08d379))
- Add logs for date parsing + enhance fromString methods in order to inspect the string for dots in order to remove such trailing substrings from an ISO 8601 string ([5b4db87](https://github.com/KomMonitor/data-management/commit/5b4db874215ea8f449ba8038075839c62f62616d))
- Add keycloak adapter and security filter chain ([dc1a481](https://github.com/KomMonitor/data-management/commit/dc1a48199a172557ad80bcb69054cab40b08af4d))
- Add missing recreation of associated indicator view table for deletion of single timestamp ([c49b2df](https://github.com/KomMonitor/data-management/commit/c49b2df3cd059d04ff194d09846c6205fbbcbe87))
- Add topicResource property to subTopics ([5b6034c](https://github.com/KomMonitor/data-management/commit/5b6034c8b99ef9861d9510ceae0451a48efd1d1c))
- Add options "DAILY" and "WEEKLY" to updateInterval ([0bffe39](https://github.com/KomMonitor/data-management/commit/0bffe399554188e964bd3df1fc3d64a3c7915958))
- Add Keycloak adapter config properties ([07f1dfd](https://github.com/KomMonitor/data-management/commit/07f1dfdfc8405460e7c369d726d015be903ed3e8))
- Add support for role mapping when create indicators ([c5d4e5c](https://github.com/KomMonitor/data-management/commit/c5d4e5c67ec2a59e9a9dd5ac6196b12656b10c50))
- Add role update for indicators ([0650b9b](https://github.com/KomMonitor/data-management/commit/0650b9bf9f7e87b49ec058f2a6da9db8823365fb))
- Add role mapping for georesources ([7e3789c](https://github.com/KomMonitor/data-management/commit/7e3789c03af1db2c7dc62829479b402842a22633))
- Add role mapping for spatial units ([595ef84](https://github.com/KomMonitor/data-management/commit/595ef8498bc5950a9d5aaa68f2daec6647756535))
- Add abstract provider for authorization information ([0369709](https://github.com/KomMonitor/data-management/commit/0369709689bb4aa370846d33fac75c96a7d01a24))
- Add AuthInfoProvider implementation for Keycloak ([b9e38a4](https://github.com/KomMonitor/data-management/commit/b9e38a4330992a1457dab86906b8c73e16f34639))
- Add factory for AuthInfoProvider ([cb35348](https://github.com/KomMonitor/data-management/commit/cb35348e5cc9bf252a04b3fcf3126ea870c6511d))
- Add secured getGeoresources endpoint ([698deeb](https://github.com/KomMonitor/data-management/commit/698deebf2f4d7e510096ed87d0c4c8d9416fc8b6))
- Add protection for getGeoresourceById endpoint and reformat code ([a6ad98c](https://github.com/KomMonitor/data-management/commit/a6ad98c889163b193597968aaf1e1383ac1626e6))
- Add protection for getPublicGeoresourceByIdAndYearAndMonth endpoint ([2eb2071](https://github.com/KomMonitor/data-management/commit/2eb20715682f7e03786708954f4d26b10a99a4f2))
- Add protection for getGeoresourceSchemaByLevel endpoint ([16a8d67](https://github.com/KomMonitor/data-management/commit/16a8d6795ba5b910d7e1ee4d577a42a829552c74))
- Add missing expcetion handling for schema retrieving ([cf5c486](https://github.com/KomMonitor/data-management/commit/cf5c486a2e4156937eb9fdb193a43f451805c2bb))
- Add protection for spatial units endpoints ([d786055](https://github.com/KomMonitor/data-management/commit/d78605598ca1efdfd3c023caefc8df9425b2e519))
- Add public and protected endpoints for indicators ([2594663](https://github.com/KomMonitor/data-management/commit/2594663d48f52ed75ba46fafcdbac3c9a0f9b456))
- Add missing interface for public indicator endpoints ([9408306](https://github.com/KomMonitor/data-management/commit/9408306235aa0c871477c02dfe620388a71e20ad))
- Add config for Swagger base path in proxy environments ([1a07f6a](https://github.com/KomMonitor/data-management/commit/1a07f6abe273e1e5db5dbd4d3fb5fa566f66edd2))
- Add protection for script endpoints ([0acddd2](https://github.com/KomMonitor/data-management/commit/0acddd2313a96d8c76ca39a566014716aeaaafe2))
- Add repo for geoserver manager ([10c1dc4](https://github.com/KomMonitor/data-management/commit/10c1dc471837f34290e9f4dfc06c26ebf78af0fd))
- Add try catch block to prevent error on update indicator metadata, if database table/view is not present for OGC service publishment ([05327d9](https://github.com/KomMonitor/data-management/commit/05327d94c1c4a61d9f983008520125f92d56f62e))
- Add check for admin role ([866e875](https://github.com/KomMonitor/data-management/commit/866e87586bff937976a6fe292bbd18fa375de47f))
- Add initial admin role setup script that is executed each launch ([a1f6cc8](https://github.com/KomMonitor/data-management/commit/a1f6cc8a0b16c01212c768533d8be4ad945831ce))
- Add missing logic to mark old spatial features as outdated if new input feature dataset doe not contain them any more --> ensure consistency of data in whole timeline ([b6d0c33](https://github.com/KomMonitor/data-management/commit/b6d0c33c1603e560a8f32ca505482ed1845eaa7b))
- Add maven release plugin ([b206fa9](https://github.com/KomMonitor/data-management/commit/b206fa9fc81c1b43213643523eff5ba189a5ab42))
- Add docker layer cache to build and push to dockerhub action ([5a0df41](https://github.com/KomMonitor/data-management/commit/5a0df41f161301f641bbe1de900a35de45c51fea))
- Add new github action ([06e1cd7](https://github.com/KomMonitor/data-management/commit/06e1cd78549e1ebeea474e1e3826a018715ff329))
- Add new scriptType parameter to model ([37908e8](https://github.com/KomMonitor/data-management/commit/37908e804f727dfe4067f5acb433f61ea1910f43))
- Add displayOrder and referenceDateNote to indicator data model ([36e6790](https://github.com/KomMonitor/data-management/commit/36e6790add6ab280f32f3a455371d663f874713c))
- Add a new setup program that will be executed after app launch to insert potential missing database properties ([c3aed11](https://github.com/KomMonitor/data-management/commit/c3aed11dd9ac9121e37e10a0334414f53a8837eb))
- Add auto update changelog plugin for maven release plugin ([132d929](https://github.com/KomMonitor/data-management/commit/132d92929a7056710cba2fba6c44e6c6db0841e3))

### Changed

- Super ([dbb85ff](https://github.com/KomMonitor/data-management/commit/dbb85ff961dbfcbd9b049627648c35634161e05f))
- Initial commit with implementation of topics ([ef47dbd](https://github.com/KomMonitor/data-management/commit/ef47dbd8d53675f4001b5acc6b6e8ee65c318baa))
- Merge branch 'master' of http://gitlab.fbg-hsbo.de/kommonitor/kommonitor-data-management-api ([9a61264](https://github.com/KomMonitor/data-management/commit/9a612646c6633069d98cc42b9f2c0234e7195779))
- Non-HSBO-LAN test ([d7490a6](https://github.com/KomMonitor/data-management/commit/d7490a6a0bfad4235b6c79e091caec8378eb002b))
- Testcommit ([f5758fe](https://github.com/KomMonitor/data-management/commit/f5758fef90c60bb8082904f6f879769f778a7038))
- Merge branch 'develop' of http://gitlab.fbg-hsbo.de/kommonitor/kommonitor-data-management-api into develop ([55e8935](https://github.com/KomMonitor/data-management/commit/55e893564b0be02b994f43a74fa755f5c80e0316))
- Restructure model package ([e6a11a6](https://github.com/KomMonitor/data-management/commit/e6a11a6846f586ef037d8d297be3a6c4b9105ec7))
- Introduce TopicsEntity as database representation class. ([a1710ba](https://github.com/KomMonitor/data-management/commit/a1710ba27f054c7bd6560097a64c0220364735a3))
- Exception handling ([9df3edd](https://github.com/KomMonitor/data-management/commit/9df3edd41fce63019e05c28d8eb993e380fcab17))
- Implement roles ([86c047a](https://github.com/KomMonitor/data-management/commit/86c047aabe310891ae0dfff8b9926ec250dd306c))
- Create Georesources classes ([5a272d1](https://github.com/KomMonitor/data-management/commit/5a272d1edbbefba148be7c33dcb110db2305e5f4))
- Rename to Kommonitor specific name ([06d5387](https://github.com/KomMonitor/data-management/commit/06d53875a807d340a5e24c283acec5be608724ed))
- Minor format issues and deletion of unneeded imports + fix reference to GeoresourceEntity ([20892e6](https://github.com/KomMonitor/data-management/commit/20892e6311e1c6f7df173773ac1540fd6a903415))
- Properly implement management of users, roles and privileges. Also add InitialUserRolesSetup which is performed automatically after startup of application. It will predefine an admin role with read and write privileges ([7808bd6](https://github.com/KomMonitor/data-management/commit/7808bd638fc8f9d3a13ea2277074b0a19a1e20ac))
- Provide a first implementation draft to store features from GeoJSON to database ([16fb0df](https://github.com/KomMonitor/data-management/commit/16fb0df617f65516d2158cf0c5935232cc5cfe24))
- Started implementing Metadata - Entity ([530b10f](https://github.com/KomMonitor/data-management/commit/530b10fa25ac4640ae6a8c2c66d9a74fbb874b0e))
- Implement metadata entities for georesources and indicators ([926f679](https://github.com/KomMonitor/data-management/commit/926f6796f75677f13ec0a885393b3d7344b62fb7))
- Merge branch 'develop' into geojson2db-management ([3988a2a](https://github.com/KomMonitor/data-management/commit/3988a2aa95f2510e019e0bd8fab38791add6c4c3))
- A little refactoring. Create a helper util class for generic database functionalities ([226a0e6](https://github.com/KomMonitor/data-management/commit/226a0e6587ec4997e3f71e09763158aa5820e251))
- Replace model classes relevant for Indicators due to change in indicatorValueMapping ([5c211e1](https://github.com/KomMonitor/data-management/commit/5c211e1fb5a26f5a7aeb81702e6b820e25b5b6ea))
- Provide a first implementation draft for persisting indicators ([000d9b6](https://github.com/KomMonitor/data-management/commit/000d9b6e797fc7274199cbe7b08d160a5426eaa8))
- Refactoring for cleaner code ([1e4c351](https://github.com/KomMonitor/data-management/commit/1e4c3517e25e0c4024bc2f45b52d7d05237c0a2d))
- Refactoring. Extract String value as Constant to make it reusable by other components ([7a2560d](https://github.com/KomMonitor/data-management/commit/7a2560d3f464ecb8d2646ec7f2b71ac084a662cb))
- Forget to stash this file in last refactoring commit. ([bff64c6](https://github.com/KomMonitor/data-management/commit/bff64c602c65ddd660ef4fb8e7b74b2fbb27ea31))
- Change entity  type to MetadataSpatialUnitsEntity ([ac49fa7](https://github.com/KomMonitor/data-management/commit/ac49fa7f9946470114bbae6f5cb3193d7ea5888b))
- Delete redundant UpdateIntervalEnum ([f84c6af](https://github.com/KomMonitor/data-management/commit/f84c6af1b3dd9242e3c82035fadb69839492b962))
- Change return type to String, thus returning the  created dbTableName ([38a5d7e](https://github.com/KomMonitor/data-management/commit/38a5d7e935a8ab6cd494eb20d0a2a066c4786c7f))
- Implement add spatialUnit ([f0f5ae6](https://github.com/KomMonitor/data-management/commit/f0f5ae61db6bfc88a761169461eb18e96474091b))
- Provide implementation drafts for delete, update and get spatial units ([49f1972](https://github.com/KomMonitor/data-management/commit/49f1972d30c7aafd029ccf4783b2e734d5d4b8bd))
- Replace swagger.json due to update of CommonMetadataType ([269af54](https://github.com/KomMonitor/data-management/commit/269af5417b82e54e9699fbaa9d1a4787448f7d3f))
- Change data model (AvailablePeriodOfTime using earliest and latest date) ([0f7b2e3](https://github.com/KomMonitor/data-management/commit/0f7b2e3ecd18254c248a0f4e49d70be86258f15f))
- Merge branch 'geojson2db-management' into develop ([8ca7f89](https://github.com/KomMonitor/data-management/commit/8ca7f896d70e210de527825ef5aa12d99b105f6c))
- Further drafting for get spatial units metadata ([e5ed135](https://github.com/KomMonitor/data-management/commit/e5ed1359884fd96bb86c69d7b74112cd73415c23))
- Implement getSchema ([414368b](https://github.com/KomMonitor/data-management/commit/414368b282980302f4720af9085282ff4a0a91e1))
- Spatial Units get methods for date ([5d2b2c4](https://github.com/KomMonitor/data-management/commit/5d2b2c4d9ec23c1890ab32383799cc2f4ee04c21))
- Implement deletion of FeatureTable ([49f1787](https://github.com/KomMonitor/data-management/commit/49f178752eb2c64f87e4a9f90966b8085b1143d3))
- Comment out ssl as db does not support it in every case ([5596be4](https://github.com/KomMonitor/data-management/commit/5596be41baa6a53e1f385ad12ed94b7ae557907f))
- Quote identifiers of table and columns. Necessary due to case sensitivity ([15be807](https://github.com/KomMonitor/data-management/commit/15be80793206f9f2a6529f7d8284e22d18ee5863))
- Provide simple test class for AvailablePeriodOfValidity ([04151bd](https://github.com/KomMonitor/data-management/commit/04151bda7acac970219770934998dc942bcf97c0))
- Partially implement updateResurceMetadataEntry ([c48c7c5](https://github.com/KomMonitor/data-management/commit/c48c7c545dfcf6aa5e5fbe936be9aabb6f587698))
- Preimplement additional indicator specific method to update metadata entry ([57bc868](https://github.com/KomMonitor/data-management/commit/57bc868005c3ec15792f439b4c623ae4a1038aed))
- Rename georesources metadata repo ([6bbe836](https://github.com/KomMonitor/data-management/commit/6bbe836b61cd048521f7f644a0cc8be913f07dc2))
- Rename property ([8a426d2](https://github.com/KomMonitor/data-management/commit/8a426d2658fc93d7bda2b6bbcba4785484cd9048))
- Delete unnecessary entity classes ([f444589](https://github.com/KomMonitor/data-management/commit/f444589c943ad91c972afd28f415e085cb30286e))
- Implement GeoresourcesManager (except for deleteByIdandDate) ([56aeae3](https://github.com/KomMonitor/data-management/commit/56aeae38d65123df1e53233ee740d8ec9b9150f2))
- Stash changes for a quick merging / hotfix issue with datamodel ([501d907](https://github.com/KomMonitor/data-management/commit/501d907b9c7c0fd48a191252ff0afdc53b199734))
- Implement methods ([6c75ea3](https://github.com/KomMonitor/data-management/commit/6c75ea3dad83234f82ca37a83862a856a25adb8b))
- Merge branch 'develop' into geojson2db-management ([046743c](https://github.com/KomMonitor/data-management/commit/046743c6c5458e33c1c641f35c8f5039703ecf2c))
- Hotfix for datamodel issues. add properties unit and processDescription in indicator POST and PATCH input types. also fix compile errors due to missing exception in managers ([bd21050](https://github.com/KomMonitor/data-management/commit/bd21050fb7cfd82e612e3ffb24d9f9598be82e7d))
- Incomplete implementation draft to update spatialUnit features ([0814bd2](https://github.com/KomMonitor/data-management/commit/0814bd2a57b172d8904d3c5cb68a465632f1b6b5))
- Merge branch 'develop' into geojson2db-management ([776bb0e](https://github.com/KomMonitor/data-management/commit/776bb0e08f12d74888ba93069870cea95facee65))
- Find  dbFeature with same id where validEndDate is null or in the future ([2fd75bc](https://github.com/KomMonitor/data-management/commit/2fd75bc0354a7f17a90a100acc298efccac20ebc))
- Refactor mapping between java.util.Date and LocalDate. refactor all manual conversions with method from DateTimeUtil helper class ([52202c6](https://github.com/KomMonitor/data-management/commit/52202c63ac0344947f7194352096a7c1516256d7))
- Another testCommit ([36f8473](https://github.com/KomMonitor/data-management/commit/36f84735d3865e41667a219a261c9d7c9e57ee50))
- Complete first draft of updateSpatialUnit implementation ([72ecbc5](https://github.com/KomMonitor/data-management/commit/72ecbc5a6f9a2b701aa319ec3b383b19e107a479))
- Preparations for testing of updateSpatialUnit, --> no runtime error, but output is not yet as expected. ([6547ed2](https://github.com/KomMonitor/data-management/commit/6547ed28090389bb77363ed455f85d3d5cec69bf))
- Refactoring. split up gigantic updateFeatures method into several smaller units ([bf33958](https://github.com/KomMonitor/data-management/commit/bf339584f36f2a76d1cb755cd2f2df12ecc03f40))
- Improve data model concerning references to indicators and georesources ([e34fc3d](https://github.com/KomMonitor/data-management/commit/e34fc3d896915dd411527380ad13e396db7e5c00))
- Commit due to branch change ([6781161](https://github.com/KomMonitor/data-management/commit/678116100075e5dcc8408356e13069f0fe4b28e3))
- Update TODOs ([d0fe898](https://github.com/KomMonitor/data-management/commit/d0fe898c420d144950b28b290bf159de91e82446))
- Merge branch 'develop' of http://gitlab.fbg-hsbo.de/kommonitor/kommonitor-data-management-api into develop ([8089d4e](https://github.com/KomMonitor/data-management/commit/8089d4e6232134a81f69b48966f46000b8aeab3b))
- Implement check, which dbFeatures are no longer valid ([857a3e2](https://github.com/KomMonitor/data-management/commit/857a3e2687ba0e16baa7f66f9201e3f3ba223926))
- Replace resource file, 1 city district has been removed to test marking as outdated ([a43d7f7](https://github.com/KomMonitor/data-management/commit/a43d7f726cdfc986536c83cc404787671c4423cf))
- Improve logging and tracking of marking as outdated ([5193d47](https://github.com/KomMonitor/data-management/commit/5193d4738455e65d3972d59782e21deaf1718eca))
- Merge branch 'geojson2db-management' into develop ([6790d14](https://github.com/KomMonitor/data-management/commit/6790d14c19254b6cb796a0d1267f9ecfc72816f3))
- Implement references ([b06c1a7](https://github.com/KomMonitor/data-management/commit/b06c1a733709eeb7b5450d9c290160a3e1771b64))
- Move resources to another package and fix error within georesourceRefenece ([9883c66](https://github.com/KomMonitor/data-management/commit/9883c66b95fce42d4757d81687c51995d7b62188))
- Moving to another package ([eb7bc82](https://github.com/KomMonitor/data-management/commit/eb7bc823ed97b220f661cf6af345662a9b9ef6a1))
- Implement missing functions of ReferencesManager ([a039a8c](https://github.com/KomMonitor/data-management/commit/a039a8ccd10c88759a90258262f0be975324a65d))
- Rename feature-management classes ([c07d583](https://github.com/KomMonitor/data-management/commit/c07d583d6e193a6a94b337d714ab4d4b319875bd))
- Implement update features for georesources. also refactor method for better reuse ([4fea88b](https://github.com/KomMonitor/data-management/commit/4fea88b3ecbcbd1bc782edcf363f39ad45ae6163))
- Use constant value. input dataset has to have the required property! ([57a2300](https://github.com/KomMonitor/data-management/commit/57a23005edada586519e0ca19bd0a08b610c7920))
- Provide vast parts to implement indicatorMapper. However restructuring of indicatorValue table and metadata linking is required ([0b10ff3](https://github.com/KomMonitor/data-management/commit/0b10ff34696bc5c1237d96e580730dfa7137d4a0))
- Restructure handling of indicators. we need another join table to join indicatorMetadataId to associated spatialUnit and the indicatorValueTable as well as the featureViewTable. This changed a lot of code associated to indicators ([9641711](https://github.com/KomMonitor/data-management/commit/964171126d4b27d1a702bf8e26beda75d368659c))
- Implement updateIndicator value table ([ccf08fc](https://github.com/KomMonitor/data-management/commit/ccf08fc1bf620e48e8194d6436c9306b9f2de6bb))
- Implement getValidFeatures for indicators ([6a97a0e](https://github.com/KomMonitor/data-management/commit/6a97a0e5d871a1bbf758f27f9ab7b3cb9be2f42c))
- Some renaming of indicator methods and implement delete functions ([06e9928](https://github.com/KomMonitor/data-management/commit/06e99280106875e5785de1c9176edb11753e52bb))
- Implement ScriptController ([d87f207](https://github.com/KomMonitor/data-management/commit/d87f207d300bf24fee8268e1d4a2b40293557659))
- Implement ScriptManager and ScriptMapper ([875bb00](https://github.com/KomMonitor/data-management/commit/875bb00f75de231c5e11246efd734990809257a0))
- Redesign script API, change method to fetch script metadata by indicatorId to return only one instance. Add getScriptCode method. make some code adjustments ([a3f940d](https://github.com/KomMonitor/data-management/commit/a3f940d18e142bd83ffdabaaaead8cfbd4506745))
- Redesign api for spatialUnits. It is better to also use the spatialUnitId as identifier and path variable instead of spatialUnitLevel. ([6bc081e](https://github.com/KomMonitor/data-management/commit/6bc081e62cb3934f7554d18f7cbabb9cc2c88630))
- First simple implementation to publish a db table to geoserver ([a4a2991](https://github.com/KomMonitor/data-management/commit/a4a299128236a504432c7c6f3eb15fa7651d4232))
- Integrate OgcWebServiceManager within spatial feature controller and manager classes ([1dc12cd](https://github.com/KomMonitor/data-management/commit/1dc12cde4e6fd26403fac7d3ef40d87e4aa59fd9))
- Register JavaTime module in Jackson objectMapper to fix parse problems for input LocalDate JSON encodings ([17dc714](https://github.com/KomMonitor/data-management/commit/17dc714e0775b059cac9897ded7ace1b0d215b01))
- Change from save() to saveAndFlush() in order to enforce writing to databae when calling saveAndFlush() ([f27ebe8](https://github.com/KomMonitor/data-management/commit/f27ebe877010de594b2b2075719d850eebbafcae))
- Ensure proper instantation for classes with static methods and static references to repositories. They have to be instantiated as Bean with custom constructor, otherwise ref cannot be resolved ([b2a67a8](https://github.com/KomMonitor/data-management/commit/b2a67a83d99567a0c82543a41a845c82ac485f61))
- Dockerize application, but code fixes will be required ([56f59d7](https://github.com/KomMonitor/data-management/commit/56f59d774cb52f4114b7115fcf6f321524a97011))
- Replace properties file use, instead use springs ENvironment to fetch environment variables at runtime ([879a09e](https://github.com/KomMonitor/data-management/commit/879a09e8b73a21b0e459ab59e9f4a2e3ab9a2c9f))
- Delete unneded properties file ([edc927c](https://github.com/KomMonitor/data-management/commit/edc927c24ea8be9a2650b16328678295db520b0e))
- Delete old copy of old docker compose setup ([247d3b6](https://github.com/KomMonitor/data-management/commit/247d3b61560d9f79e719efca1a6e96aaaedf441b))
- Change Overview types to contain WMS and WFS URLs. ([e4fa4b4](https://github.com/KomMonitor/data-management/commit/e4fa4b416367e46a2e2e0338c51b6f8d6f9047f6))
- Correctly set the WMS and WFS URLs within each metadata table ([dd935eb](https://github.com/KomMonitor/data-management/commit/dd935eb0bfe77d7c45c5093cb467c897c31e6102))
- Set URL of OGC services back to wms, wfs, wcs after confirming that they work as well. ([74fe577](https://github.com/KomMonitor/data-management/commit/74fe577a1ad0e6ec5672bba93e43e883e9568561))
- Alter the REST endpoints for scripts regarding the use of indicatorId. Otherwise ambiguous use of the same endpoint occured for scriptId and indicatorId ([8ea40fe](https://github.com/KomMonitor/data-management/commit/8ea40fe3f7c5b23bff396f90e263c77cd21ba2e3))
- Alter definition of creationType for indicators. ([6d858f7](https://github.com/KomMonitor/data-management/commit/6d858f74a88948141681c20c21d4729e5f84391a))
- Better and clearer naming of the referencing property names, Still work in progress though ([576885b](https://github.com/KomMonitor/data-management/commit/576885bbeffa2c59738ba2c0f40d2dd5e77a2d54))
- Escape all named entites with \1" ([c0a7b83](https://github.com/KomMonitor/data-management/commit/c0a7b8365905a67b26289c4f450c2de4dcb73279))
- Explicitly cast attribute value to character ([be5ad50](https://github.com/KomMonitor/data-management/commit/be5ad5011c5590bee629fc0dc6a17819d4a4826c))
- Refactored the naming ([bd703b8](https://github.com/KomMonitor/data-management/commit/bd703b8f40e3712fd98d9c3c36d7c9b422583159))
- Persist name of indicatorValueTable within metadata ([8dcf8d1](https://github.com/KomMonitor/data-management/commit/8dcf8d1c3531ff4aab4b9fe03a46c1355881c407))
- Throw Exception, when layer cannot be published in Geoserver ([cea22af](https://github.com/KomMonitor/data-management/commit/cea22af78a375d3284a9c1560f4445786443e9ee))
- USE jdbc cONNECTION INSTEAD OF pOSTgISdATAsTORE TO DROP INDICATOR TABLE WITH cascade FLAG THAT ALSO REMOVES CORRESPONDING VIEW ([3fb617f](https://github.com/KomMonitor/data-management/commit/3fb617fc5d4369fef4f671e9845492265aed0708))
- Allow POST indicators to create only the metadata for the indicator without actual indicator values (which is required to create an "empty" indicator that can be computed by a script!) ([5915f07](https://github.com/KomMonitor/data-management/commit/5915f07f9d4078e57ee3fdc2256b52a7b9501922))
- For indicators a list of ogcServices must be returned containing the service urls and the reference to the spatial unit, here as spatialUnitName ([a7dc78d](https://github.com/KomMonitor/data-management/commit/a7dc78d792d6754b7d5704222952e018e26abf39))
- Implement error handling when creating resources for the first time. Should any erro occur, then delete all partially created resources if they exist. ([4bc75d2](https://github.com/KomMonitor/data-management/commit/4bc75d248e1d8b3e2a40dc498c2bb53bf3c9ba16))
- Change Script API to use Base64 encoded String as Input for ScriptCode in POST and PUT; also return ScriptCode via GET as application/json file instead of String ([774dc69](https://github.com/KomMonitor/data-management/commit/774dc694f52c2aa9d37b0e45bcc01acd57a941b6))
- Prepare Script API to return the script template as Javascript file instead of String ([cbaacb0](https://github.com/KomMonitor/data-management/commit/cbaacb0f3eac97d4f7e7771ea629d65d75eb97a2))
- Throw errors on database interactions ([fd43c94](https://github.com/KomMonitor/data-management/commit/fd43c94a7b76b9b7ce941ee344f017739ca4e50a))
- Correct implementation of getValidIndicators. it now checks against validSTartDate and validEndDate of the associated spatial unit features ([48f8a33](https://github.com/KomMonitor/data-management/commit/48f8a3349f8f537b872795b80d089629b599252b))
- Ad check to verify that referenced georesources and indicaotrs actually exist ([8e064c7](https://github.com/KomMonitor/data-management/commit/8e064c7f0c2ab3ad15c2f5ba32e65d5a8df1e9f6))
- Change docker-compose files. remove geoserver / define geoserver in a separate docker-compose file ([510fc7c](https://github.com/KomMonitor/data-management/commit/510fc7c56f0ae68c605f2d973e657633186b6421))
- Sort availableDates in ascending order ([f86d0c4](https://github.com/KomMonitor/data-management/commit/f86d0c417e32ac2cef44997e5e677c99611ad28b))
- Make some parameters have unlimited database size for textual content. ([6e1ed6a](https://github.com/KomMonitor/data-management/commit/6e1ed6a1ab45534ce94236ec6fa8d114ef3ed6fb))
- Change order of view columns. make fid from indicator the first column to prevent any sorting issues, when other tools try to sort entries after the first column (e.g. GeoServer/Geotools when calling WFS request) ([1b51f87](https://github.com/KomMonitor/data-management/commit/1b51f87efadf6406f4ce8cce6ac690fb2f25f153))
- Make indicator "view" as normal table with primary key to overcome WFS sorting issues. nothing else works properly. TODO currently two tables exist per indicator, make it one single table causing various changes in code ([fe1594a](https://github.com/KomMonitor/data-management/commit/fe1594aa34096f672877aed503da3d44b9c66f59))
- Implement temp indicator table creation and deletion to only have one single indicator table after add/update ([e63c112](https://github.com/KomMonitor/data-management/commit/e63c11279719722921d3486a488a722aa036cdae))
- Improve naming of indicator OGC services. It now inlcudes indicator name and spatial unit name ([0c4939e](https://github.com/KomMonitor/data-management/commit/0c4939ea0eea6616cb0e5fa11e48252ef69d36b0))
- Start introduction of  classificationMapping types to handle default classification and rating ([a116931](https://github.com/KomMonitor/data-management/commit/a1169312187c90cb2c560e6ece8b7f894eba2952))
- Implement database storage of default classification mappings ([5435551](https://github.com/KomMonitor/data-management/commit/5435551b40d4e377d31481737cb7369d15fe3d7c))
- Also allow defaultClassification update within PUT requests ([ada1d5c](https://github.com/KomMonitor/data-management/commit/ada1d5c25cdc9d8ef601e54c47c8e2dd845d4849))
- Make date prefix public to access it from other classes ([8707bac](https://github.com/KomMonitor/data-management/commit/8707bacbc114a53ce3de13b770eb08979bc91f36))
- Prepare indicatorManager and indicatorDatabaseHelper and web service manager to create and publish layer style. Add functionality to retrieve all indicator values for a specified column as list ([e64bec9](https://github.com/KomMonitor/data-management/commit/e64bec910683504eaeddee60b95cfc42f0e3665d))
- Implement a method to retrieve the featureCollection as result ([0f56dc6](https://github.com/KomMonitor/data-management/commit/0f56dc681da43e71e704348acd896afbc718aa8a))
- Implement code to generate and publish a StyledLayerDescriptor for the most current date property of an indicator ([e6e1c18](https://github.com/KomMonitor/data-management/commit/e6e1c183fb8c019d16c52648afb56566ac9eb24e))
- Implement setup of default style when publishing a layer on Geoserver ([b7f158c](https://github.com/KomMonitor/data-management/commit/b7f158cf512892a2a8df8b217fa58ab999cf8515))
- Allow defaultStyleName to be saved within DB and also be returned as metadata to clients ([055423d](https://github.com/KomMonitor/data-management/commit/055423d1efda0670ec5bcaf180e26d843234a190))
- Append the name of the targetProperty to the style name ([c7f4e6e](https://github.com/KomMonitor/data-management/commit/c7f4e6e296219f71d6af9797542257ff9ad054c4))
- Prepare and start integration for new indicator API methods to respond with a feature list without actual feature geometries (in case a client only wants the indicator values and not the geometries, to keep response file size low) ([d6b2202](https://github.com/KomMonitor/data-management/commit/d6b22022a0842e75ea8f142e08ab25525be09d65))
- Implement fetching of indicator properties without geom for indicatorId and spatialUnitId ([d1040aa](https://github.com/KomMonitor/data-management/commit/d1040aabb413daaf18d9ec019ab52319ca7b4b7d))
- Implement indicator feature properties retrieval for id, spatialUnitId and valid timestamp ([c765b7f](https://github.com/KomMonitor/data-management/commit/c765b7f8e9d8eb72008e3dcb20707c76e83066ec))
- Implement sorting by natural order (alphabetically) for georesources, indicators and references, scripts, topics ([295d783](https://github.com/KomMonitor/data-management/commit/295d783501a891ed24b0fc0aaa0a1912047729f4))
- Implement sorting function for spatialUnits sorting hierarchically beginning by the highest level (containing the most less features) ([bf1a02e](https://github.com/KomMonitor/data-management/commit/bf1a02e9cf5ab0fce487c354676f8c8ee8cd4a05))
- Apply default values in case any environment variable cannot be found ([660d71f](https://github.com/KomMonitor/data-management/commit/660d71fa1c17ab20521c2498f72c1607a3f1df16))
- Change basePath to "management" ([a84a68b](https://github.com/KomMonitor/data-management/commit/a84a68be34379fb1b60cff776559a92a055630ff))
- For now remove home controller redirecting to swagger-ui.html ([bfc5352](https://github.com/KomMonitor/data-management/commit/bfc5352a18b7dc0928da532a295da4f7ae1df948))
- Shorten Dockerfile to really needed stuff ([17321a5](https://github.com/KomMonitor/data-management/commit/17321a5b08c78934d1cdcf6eca34ce50c4b30067))
- Place all environment variables from geiserver.env directly in docker-compose file ([7d7df6e](https://github.com/KomMonitor/data-management/commit/7d7df6e808986427065bfce235053d29987c785e))
- Adjust logging level. reduce many logs of spring and hibernate ([7a852f3](https://github.com/KomMonitor/data-management/commit/7a852f3b75a04a555c2f1a43908fc35ed92794c6))
- Implement customization of POI marker symbols via metadata ([e52cb11](https://github.com/KomMonitor/data-management/commit/e52cb11e4dc9c41667e09528cbbf595fb5e3f8ff))
- Also add customizable poi symbol color ([b34be12](https://github.com/KomMonitor/data-management/commit/b34be1248f4ce0c66c754d133b41afb5394181de))
- Make OGC service management optional via configuration ([024b0a0](https://github.com/KomMonitor/data-management/commit/024b0a030d0164fc74dbcf981892a33e7358f2e3))
- Prepare POM and app to switch between JAR and WAR build ([6fee187](https://github.com/KomMonitor/data-management/commit/6fee1879397fb911075c6b6bc354089440511b4a))
- Delete unit tests that require a special database ([f9c1db9](https://github.com/KomMonitor/data-management/commit/f9c1db9989e5fd734ef8e4c2a8c60a70d4ec7a1c))
- Implement a geometry simplification option in API that allows none, weak, medium and strong geometry simplification of spatial resources ([0825f6f](https://github.com/KomMonitor/data-management/commit/0825f6f0ee52db49c13cd700cfafd32974525162))
- Reenable required plugin to create executable JAR ([5eab5f0](https://github.com/KomMonitor/data-management/commit/5eab5f03d2153df47eada7814ecf75bcaff5e931))
- Increase sequence number ([0b242d0](https://github.com/KomMonitor/data-management/commit/0b242d0c67c3f5d219c11c31a5498c9654fc8d13))
- Reset database config ([9bf338f](https://github.com/KomMonitor/data-management/commit/9bf338fc43e0b9ccd5c0a8247a58643858c263d1))
- Deactivate check method on indicatorUpdate in order to allow NoDATA values (i.e. as Float.NaN) ([e11c1af](https://github.com/KomMonitor/data-management/commit/e11c1af7a060e24b412c083876e54f8f208cb644))
- Rename "spatialUnitFeatureId" and "spatialUnitFeatureName" to "id"/"ID" and "name"/"NAME" to shorten and simplify property names and make them usable for georesources and spatal unit features alike ([52db652](https://github.com/KomMonitor/data-management/commit/52db65234baf4a304b02194783e0c06d19f771a3))
- Specific deployment details for ESH ([9ab331a](https://github.com/KomMonitor/data-management/commit/9ab331aba0e930fb6ae74828639394ea0c7be75b))
- Allow that features may be submitted with a "validStartDate" property to initialize features life cycle directly from this property value ([f262971](https://github.com/KomMonitor/data-management/commit/f26297150b83adebc02997a1de118fb0d60fd009))
- Switch compare order on update features. 1. check DB features, then compare input features ([90236ff](https://github.com/KomMonitor/data-management/commit/90236ff7155a4f6d45d432a4ab5883c7fea798a5))
- Start license management with initial configuration and files - license is currently just temporary ([cf2fcc6](https://github.com/KomMonitor/data-management/commit/cf2fcc695220f4914e8c82300f2f1ebe6f6f1095))
- More comments ([90567d8](https://github.com/KomMonitor/data-management/commit/90567d829142af1e7ca97096326cf325e24c5e6c))
- Delete unneeded docker folder ([1cca72c](https://github.com/KomMonitor/data-management/commit/1cca72c34e5c4c3bbf60261ed5bb557058fb56e3))
- Some fixes and improvements to the README ([ba0c79c](https://github.com/KomMonitor/data-management/commit/ba0c79cb3224c0bc2264b8c356b141c449fda702))
- Comment out build plugin executions ([36fb36a](https://github.com/KomMonitor/data-management/commit/36fb36aae44e591d1abd42bf03726949bbe80ea1))
- When inserting new features, properly handle start and end date (allow that features may have individual start and end dates) --> adjust filter expressions ([f523cc7](https://github.com/KomMonitor/data-management/commit/f523cc765d8966a4c21a1db2912417dff948178b))
- Again fix false check for array range ([b71ef54](https://github.com/KomMonitor/data-management/commit/b71ef546efe59a659ea7bdf30beed6ca0cdd03bd))
- Set start and end date on feature initially if missing ([4e00dfb](https://github.com/KomMonitor/data-management/commit/4e00dfb338b0b52eedb40e246e01b35b4c1bfb90))
- Adjust SimpleFeatureType if required to ensure that KomMonitor specific properties are set for inputFeature ([49f17fe](https://github.com/KomMonitor/data-management/commit/49f17fe13c723ea5d115829265a56b4c5068727a))
- Again make indicator tables as Value table and View - will require further adjustment and way more tests ([5629a7e](https://github.com/KomMonitor/data-management/commit/5629a7ee8fc1959d28de8846c4b810a3a419ef7b))
- Create gt_metadata_pk table on startup if not exists; also apply ON CONFLICT DO NOTHING to INSERT INTO gt_metadata_pk table to prevent conflicting entries and errors in indicator creation ([1b70967](https://github.com/KomMonitor/data-management/commit/1b709674e852f5608082e7fb02721e18be84fdc4))
- On update indicators make sure that new features are added as well ([06ea029](https://github.com/KomMonitor/data-management/commit/06ea0291a08171727c9cb6b12ccfa61584f012ab))
- Renaming variables to reflect view usage and remove delete statement in updateIndicator, which would now delete the values table ([f1e3d64](https://github.com/KomMonitor/data-management/commit/f1e3d64d4e31cee15691cc0bfa0c0b2ba92fba53))
- Enhance metadata with missing properties ([48d9ad3](https://github.com/KomMonitor/data-management/commit/48d9ad3377ea59384b57e7b1a4b5dbc85de440bf))
- Auto manage spatial unit hierarchy on addition and deletion of entries ([73257d9](https://github.com/KomMonitor/data-management/commit/73257d9bd6e9da0cbecd84d66c145b5c359a4551))
- Globally enable CORS for all requests ([7fdac1f](https://github.com/KomMonitor/data-management/commit/7fdac1fee98a48dd323ef64746e6ab035d8e7d84))
- Adjust REST interfaces and implementation to return a list of available periods of validity for spatial units and georesources instead of earliestStartDate and endDate ([944c25d](https://github.com/KomMonitor/data-management/commit/944c25df3bf89af9efee767c2e555a9d017c6ecb))
- Date update ([9eda041](https://github.com/KomMonitor/data-management/commit/9eda04148e04a8edaaa0aa3861e59e924c7caa5b))
- Implement delete indicator by spatial unit id and timestamp ([48b8832](https://github.com/KomMonitor/data-management/commit/48b8832c0d590c4070f6c0caedea69507c864890))
- When deleting a spatial unit ensure that all associated indicator layers are deleted as well ([50c5f77](https://github.com/KomMonitor/data-management/commit/50c5f775633643fddaa6406fdc21c2c0adf8eb4d))
- Make indicator timestamps as explicite list property within indicatorMetadataEntity in order to boost performance when retrieving indicator metadata ([47992d7](https://github.com/KomMonitor/data-management/commit/47992d7bb587a951eba77b0ca3798089e31ea24b))
- Implement an explicit collection property storing the available periodsOfValidity of georesource metadata entities in order to boost performance ([4cff8a3](https://github.com/KomMonitor/data-management/commit/4cff8a3bf06d63aa61f6b968966c8584009b1dd6))
- Recomment out deleteAll ([0e9f785](https://github.com/KomMonitor/data-management/commit/0e9f7856dd9b97a49e60461f9c4777e123d37583))
- Implement explicit periodsOfValidity property for spatialUnits metadata in order to boost performance ([00c72e8](https://github.com/KomMonitor/data-management/commit/00c72e840d687dac02d3228877fe207adde0002c))
- Update swagger spec with various datamodel changes - implementation will follow in steps ([0dc330f](https://github.com/KomMonitor/data-management/commit/0dc330fd5e3d83e86ee8329e973850be6cd75cff))
- Implement datamodel changes for georesources ([1685b95](https://github.com/KomMonitor/data-management/commit/1685b95f281b580b6b9a8774e522991ae1d3b2ce))
- Make indicator creationType editable - only spec update ([b859c9e](https://github.com/KomMonitor/data-management/commit/b859c9ec068622520c36cdeba79b5815e24abd70))
- Implement indicators data model changes incl. handling of unique indicatory through combination of (name, indicatorType, characteristicValue) ([3af42b0](https://github.com/KomMonitor/data-management/commit/3af42b0f6c10b74ad41d221d4dd866d3973c1379))
- When deleting a topic make sure that subTopics and mainTopic/subTopic relation are deleted as well ([c645d79](https://github.com/KomMonitor/data-management/commit/c645d79d987556e336b6fef05d88f32e39a72306))
- When deleting georesources or indicators we must ensure that associated scripts and indicatorReferences are also deleted to prevent inconsistent states ([4140ae9](https://github.com/KomMonitor/data-management/commit/4140ae99d335af80c15bc9e863860bfd83e9b172))
- Replace "null" entries with "{}" to enable swagger-ui ([401b6a3](https://github.com/KomMonitor/data-management/commit/401b6a3aed4346f8009e288237f5c4e79007b45b))
- When deleting scripts make sure that associated scriptInputParameters are properly deleted in relation table first, then delete scriptINputParameterEntities and then the script ([d606ba4](https://github.com/KomMonitor/data-management/commit/d606ba466139e876c446329a2a9e6434ad19c7ff))
- Also make sure that associated required indicators and required georesources are deleted first ([05b0103](https://github.com/KomMonitor/data-management/commit/05b010327dd013c5014314d8a655cfa75dd5578e))
- If entity exists then use it ([0f8f5b0](https://github.com/KomMonitor/data-management/commit/0f8f5b0c972453e6e55ac4243043e2692b24daae))
- If periodOfValidity entity already exists, then we must retrieve it form repo ([1b7189c](https://github.com/KomMonitor/data-management/commit/1b7189c279a4c0d23b727639ac70fc3ddce49516))
- Sort dbFeatures by startDate ([e439fda](https://github.com/KomMonitor/data-management/commit/e439fda5e2e09ce967c3fc532bce5a328e64a8cc))
- When requesting ll topics metadata, only return those who have topicType === main. Otherwise all subtopics are returned as individual entities on top level, but they should only be displayed as subTopics of their respective mainTopic ([af5ec8e](https://github.com/KomMonitor/data-management/commit/af5ec8ecd743442c8bfc3330e558337b04d02a0c))
- Implement new API operation deleteAllFeatures for georesources and spatial units in order to clear database table but keep metadata entry ([9713b94](https://github.com/KomMonitor/data-management/commit/9713b9480a3a299444926adf1ef96ade3f302c9f))
- Do not throw error when there is no indicator layer to delete when deleting spatial units ([16713e8](https://github.com/KomMonitor/data-management/commit/16713e8d0699b35c6b20a473e989e196afb1198a))
- Apply sorting to applicableSpatialUnits of indicatorMetadata entries ([7164193](https://github.com/KomMonitor/data-management/commit/7164193c910f4b0a893aa7bf2ffd3271adb1af44))
- Finally solve problem with Geometry type for new spatial resource table. use generic "Geometry" for geom column instead of any more specific type. --> enables i.e. Polygon and MultiPolygon usage for same dataset ([0a4f48b](https://github.com/KomMonitor/data-management/commit/0a4f48b4a6fa041893ab6e137426b7b4a4b7b588))
- Reduce coordinate precision for geometry comparison to prevent topology errors caused by too high precision. if geometry check fails with error, then assume failed check and return false ([116515e](https://github.com/KomMonitor/data-management/commit/116515e8ae6625cc76087ce675f32d9ddf7290ed))
- Change default test db ([016acc4](https://github.com/KomMonitor/data-management/commit/016acc411f5186e085bc8ef5c986d76d4be88420))
- Comment out unreachable repo ([ae3bc2a](https://github.com/KomMonitor/data-management/commit/ae3bc2a835a40416c4d56f0dd1284a7ca16d215f))
- Delete buggy line, which was overlooked in prior date parsing bug fix ([53c9120](https://github.com/KomMonitor/data-management/commit/53c9120edffd23a3baaa8775e46e4a973d737db4))
- Some license updates and removal of unrequired code lines ([ea3c290](https://github.com/KomMonitor/data-management/commit/ea3c29014dfb515d0d5f82b9e3df680c6110f190))
- Replace usage of DeafultFeatureCollection by ListFeatureCollection in order to try to fix objectID problem caused by feature-wise parsing of elements ([d6db74b](https://github.com/KomMonitor/data-management/commit/d6db74b78161cba919c262a6cf30839fd44a90eb))
- Change return type of periodOfValidity query for start and end date --> should there be duplicate entries return as List ([03b167f](https://github.com/KomMonitor/data-management/commit/03b167f56fcc55f5ba492c249ef38a32f2e4b727))
- Refactor code ([988cf18](https://github.com/KomMonitor/data-management/commit/988cf188d7654f9045ec80c93187409f35b569ca))
- Merge branch 'develop' into feature/auth ([f1f4409](https://github.com/KomMonitor/data-management/commit/f1f4409ed88dafb2d369110fa44b2d40e6c7632a))
- Comment out info logs for dateTimeUtil date parsing as they slow down application dramatically for high number of features ([2996326](https://github.com/KomMonitor/data-management/commit/29963266d3db85913fa3a58d2b86914c8a63c1a0))
- When deleting a single spatialUnit for an indicator do not remove references or scripts! ([61cbff2](https://github.com/KomMonitor/data-management/commit/61cbff2a5050a43d010d7d77764101a52580d179))
- Set LICENSE to GPLv3 ([9f68104](https://github.com/KomMonitor/data-management/commit/9f6810478b26e59b9dcd018bdba6d5585d68cf1b))
- Make various collections as HashSet in order to prevent duplicate entries ([d7a6cd2](https://github.com/KomMonitor/data-management/commit/d7a6cd26d0e5d61b83800e4e5db3c0c3cc8d9ad9))
- Update swagger.json with additional properties for topicResource and loiWidth ([1729f2e](https://github.com/KomMonitor/data-management/commit/1729f2ef969503b3b06b121686ee216af12ef72a))
- Implement topicResource property ([dd34d13](https://github.com/KomMonitor/data-management/commit/dd34d13f6571896b74fe44a279f763bf48237a00))
- Implement loiWidth ([c31b9cb](https://github.com/KomMonitor/data-management/commit/c31b9cbab3aa64a60e986299d12fb571928f0785))
- Comment out user roles setup service ([f1660b1](https://github.com/KomMonitor/data-management/commit/f1660b1af041b0d14630857f17624b98aa753603))
- Modify topic add and update logic - the combination of topicName, topicType and topicResource must be unique, not the name only ([7629855](https://github.com/KomMonitor/data-management/commit/7629855cf371be8b562cd7366f2dd2a384c2c81d))
- Sort periodsOfValidity of spatialUnits and georesources ([a4a67af](https://github.com/KomMonitor/data-management/commit/a4a67af51dee6d4bae3e7003ae6a97de6a511e1a))
- Ensure that feature-wise insertin of validStartDate and validEndDate uses midnight (00:00:00) for date insertion ([a4a337a](https://github.com/KomMonitor/data-management/commit/a4a337aff8e4195fb21c02c741a1b83d1f1baaef))
- Allow subtopics to have the same name ([46d5283](https://github.com/KomMonitor/data-management/commit/46d52838ccc8cd65f54a013f5a260cafdd61521a))
- Improve algorithm to update indicator values + code refactoring ([e028514](https://github.com/KomMonitor/data-management/commit/e02851481cf80a3847813886a275210a738987cd))
- Run vaccuum analyse after georesource/spatial unit update ([deca98c](https://github.com/KomMonitor/data-management/commit/deca98c0a728dc567542fb477892c09852f5926a))
- Merge branch 'develop' into feature/keycloakAuth ([626f9b9](https://github.com/KomMonitor/data-management/commit/626f9b9bb9dcae76c9485485065702f0011507b2))
- Use latest Keycloak adapter ([30cc6b0](https://github.com/KomMonitor/data-management/commit/30cc6b00ba18eabc40f82ce0162a19690a0f8a2c))
- Provide basic web configuration to enable cors ([962beab](https://github.com/KomMonitor/data-management/commit/962beab39f71217ffc7bd3d66ca7789ad071eae3))
- Adjust Keycloak adapter config ([6adfdb4](https://github.com/KomMonitor/data-management/commit/6adfdb490b18e5df503a0ea84c93180acf10986d))
- Raise springfox dependency ([a5dfe5c](https://github.com/KomMonitor/data-management/commit/a5dfe5cfb51c6e664b747bdedc3fe91b22b1b278))
- Provide configuration for OAuth2 support in swagger-ui ([5dd720c](https://github.com/KomMonitor/data-management/commit/5dd720c6b9c018e8b589ce0502f6abda6bd4bd7e))
- Adjust geotools repo ([e5cb290](https://github.com/KomMonitor/data-management/commit/e5cb2904b5b3d4c34e5c5bf008da281dec3992c7))
- Merge branch 'develop' into feature/keycloakAuth ([4f6b1bb](https://github.com/KomMonitor/data-management/commit/4f6b1bba91344e490b7c7ba13820c7ef8caf00d5))
- Adjust role mapping ([44ed99f](https://github.com/KomMonitor/data-management/commit/44ed99fb289b3f502039cd7453f11be01d4fd19c))
- Set allowed roles for IndicatorOverviewType ([3f3d430](https://github.com/KomMonitor/data-management/commit/3f3d4304d81036223c4b268392a7a50e50a91999))
- Adjust role mapping for indicators ([87faa36](https://github.com/KomMonitor/data-management/commit/87faa36638a5e0668a88a6194d6990398d548253))
- Adjust AuthInfoProvider retrieving ([5bc6086](https://github.com/KomMonitor/data-management/commit/5bc6086de487362dc8a8fe2d78047c0345a093c7))
- Expand security collections ([a6d1c68](https://github.com/KomMonitor/data-management/commit/a6d1c687ac8c40711992a1528b6c4121b086a206))
- Protect getAllGeoresourceFeaturesById endpoint ([8d97856](https://github.com/KomMonitor/data-management/commit/8d97856d68c0bfefce5f4714e4f8931380382a8a))
- Adjust KeycloakAuthInfoProvider creation ([e9a3455](https://github.com/KomMonitor/data-management/commit/e9a34556ead637762e2eb71d18169f7ee9608908))
- Enhance gitignore ([3366a14](https://github.com/KomMonitor/data-management/commit/3366a14aea9ccefb77ebf85e353997cc66023d45))
- Extract public georesurces request mappings into a separate controller ([c26fc3a](https://github.com/KomMonitor/data-management/commit/c26fc3adb475dca9bbf201baaea85fa6fe315293))
- Refine keycloak security collections ([e0f34d3](https://github.com/KomMonitor/data-management/commit/e0f34d34c161130c7f03ebf112df75cd82bac38f))
- Refactor georesources manager and controller ([59d2ac6](https://github.com/KomMonitor/data-management/commit/59d2ac6549b770435233e588b3975797cec26142))
- Reformat code ([8f2d73b](https://github.com/KomMonitor/data-management/commit/8f2d73b39aa0ca7ce6d568d0259808e1a7af91e1))
- Refine security collections ([7fe7839](https://github.com/KomMonitor/data-management/commit/7fe783912e7b84d5e8d161698688eba45b735bc3))
- Adjust logging for spatail unit requests ([93de212](https://github.com/KomMonitor/data-management/commit/93de212be35bc8ee8c5ccab64073684ba9a2b3ad))
- Refactor code ([1004094](https://github.com/KomMonitor/data-management/commit/100409498bbe8c7598c8ca2283a47cdc1cd90a15))
- Implement protection for indicator endpoints ([e8a0cbb](https://github.com/KomMonitor/data-management/commit/e8a0cbbfd4f5e6e80908236b9e9f2c9044f90821))
- Merge branch 'feature/keycloakAuth' of http://gitlab.fbg-hsbo.de/kommonitor/kommonitor-data-management-api into feature/keycloakAuth ([5f18c0c](https://github.com/KomMonitor/data-management/commit/5f18c0c8d70c23bd7ae4bde28546151ed6a6d5de))
- Enable GZIP compression for responses ([62c836c](https://github.com/KomMonitor/data-management/commit/62c836c132acb3501768915416c7abba56cdd4f8))
- Merge branch 'develop' into feature/keycloakAuth ([ea5742a](https://github.com/KomMonitor/data-management/commit/ea5742a694084630419b338e8ddbd46ae21b2484))
- Introduce controller for public base paths ([7393fec](https://github.com/KomMonitor/data-management/commit/7393fecba9c75b9cfdb06965bb32e95fa74d6d50))
- Introduce public topics endpoints ([c7be521](https://github.com/KomMonitor/data-management/commit/c7be521cdf7a31f07d5ccaaf95573bd51555e208))
- Refine security constraints ([2115654](https://github.com/KomMonitor/data-management/commit/21156541b425b790ff5c81517e7f705b2f428495))
- Comment out unrequired dependency that may cause compile errors ([68f06dd](https://github.com/KomMonitor/data-management/commit/68f06dd044f3f2e66dee641a53ae326f765443c5))
- Refine role based access control for indicator metadata and values ([41ab181](https://github.com/KomMonitor/data-management/commit/41ab181eb5af5f5ccbcd3105fef698a564781355))
- Implement updating of indicator/spatial unit roles ([4767508](https://github.com/KomMonitor/data-management/commit/476750874d72803b7bd004729ccaec356c7a82ae))
- Improve delete handling of spatial resources (e.g. add try catch blocks if a sub-deletion fails;) ([8418481](https://github.com/KomMonitor/data-management/commit/8418481b441ee32fdcfb3cef9536242ee107e265))
- Merge branch 'develop' into feature/keycloakAuth ([0b5adec](https://github.com/KomMonitor/data-management/commit/0b5adeccdea50c4f2bbaf34a8f488534d13c76c3))
- Adjust securityConstrants config in order to allow GET requests for roles and process scripts for not-administrator users ([d809fbc](https://github.com/KomMonitor/data-management/commit/d809fbcb9a3b6d6a27b4fefef8fba8d93e28c2e8))
- Allow any role for protected resources ([2fbcede](https://github.com/KomMonitor/data-management/commit/2fbcede37a6ec2007dcc27cc52be8d055e984ee1))
- Adjust protected resource filtering by allowing full access for admin role ([6d7605c](https://github.com/KomMonitor/data-management/commit/6d7605c125155c2d8841cc5c956be56eadb1cfb4))
- Refactor code: use utili class DateTimeUtil ([608e627](https://github.com/KomMonitor/data-management/commit/608e6279bb2e1761731b326d803a4b5a371e7868))
- Implement AES-GCM encryption for any response objects ([d8377d0](https://github.com/KomMonitor/data-management/commit/d8377d0e50b2e2d16f742e98353201a2c8c01098))
- Implement and use AES CBC encryption instead in order to enable easier Javascript/NodeJS client implementations ([891ae53](https://github.com/KomMonitor/data-management/commit/891ae537efa4ea46ff2e3987e38331bc92df004a))
- Only use encryption for outgoinig requests, incoming request bodies are expected to be non-encrypted ([7e0c368](https://github.com/KomMonitor/data-management/commit/7e0c368c9902b6dd7eef945b2d6258f2f6e92bbd))
- Set default encryption to false ([00bbc6c](https://github.com/KomMonitor/data-management/commit/00bbc6c275db30a0151cef94889a19bc45be6f26))
- Merge branch 'develop' into feature/keycloakAuth-develop-merge ([5764c6f](https://github.com/KomMonitor/data-management/commit/5764c6ffb335cffd0439c6ca3c2ed081f467fabd))
- Set keycloak to false and change default kommonitor DB name ([9f3d94e](https://github.com/KomMonitor/data-management/commit/9f3d94e17f93cfca769c3a37aa1c3132efd5b6bb))
- Raise postgresql version in order to support newer postgres database versions ([482b42e](https://github.com/KomMonitor/data-management/commit/482b42e9f42ea4d912695b9c67d9f8c02f5043f7))
- Adjust spatial feature update logic to consider plus/minus one day when modifying DB entries WRT consistent timeline ([3dd4951](https://github.com/KomMonitor/data-management/commit/3dd4951681375ebfb555f9aec3ca38311b833ba8))
- Modify application properties and docker-profile properties ([1080fab](https://github.com/KomMonitor/data-management/commit/1080fab36e2dedd16839e22f5fde7ffc8016709b))
- Impressively improve import performance for spatial resources by removing additional management of available periods of validity, instead just query them just in time... ([3bf9573](https://github.com/KomMonitor/data-management/commit/3bf9573377bd6e304632ca27f1485e67abb53bdd))
- Refine docker build to perform all necessary build steps (maven build then docker build) ([5575999](https://github.com/KomMonitor/data-management/commit/5575999ec73b1f45314ffb24fbccd859a7a2a075))
- Create dockerhub.yml ([bc7f03e](https://github.com/KomMonitor/data-management/commit/bc7f03eb89ac0e50a3825decb5bebf4772b51747))
- Merge branch 'master' of https://github.com/KomMonitor/data-management ([0256c0b](https://github.com/KomMonitor/data-management/commit/0256c0bc916ae05d652a468098dc3bee544b276d))
- Adjust some parameters in Dockerfile and POM fixing Docker build for arbitrary versions ([f2d20a0](https://github.com/KomMonitor/data-management/commit/f2d20a0debf4636b0c93c32d2778595ea934e82e))
- Adjust exemplar docker-compose file and update README.md ([bc48355](https://github.com/KomMonitor/data-management/commit/bc48355a85864627d0d9ebe38a12009560aa4c79))
- Update sync-readme-dockerhub.yml ([3ab66a4](https://github.com/KomMonitor/data-management/commit/3ab66a4b5b628cd32f3590628cd82bc350be2e91))
- Update sync-readme-dockerhub.yml ([f1821c6](https://github.com/KomMonitor/data-management/commit/f1821c63c2b19c5798a834315d7d8e817bd1068c))
- Create separate and shorter readme for dockerhub to be automatically synced on push to master ([a83ddd0](https://github.com/KomMonitor/data-management/commit/a83ddd0c89cc454e8bfd216fd066645c1dcd8b5a))
- Improve code markup ([c602192](https://github.com/KomMonitor/data-management/commit/c60219233c6ff0ea5fd1c4a089e134c01adcaea0))
- Default displayOrder to 0 ([eef7cc5](https://github.com/KomMonitor/data-management/commit/eef7cc51715223ccbe5c49e493c8aeb9619404f1))
- Implement new method to update indicator displayOrder for array of indicators ([387cddf](https://github.com/KomMonitor/data-management/commit/387cddffe2fa542854300ee5cdfe4dcabe207247))
- When deleting any spatial resource ensure that any linked role is deleted prior to deleting associated metadata entry; otherwise constraint errors lead to inconsistent database ([aab18f1](https://github.com/KomMonitor/data-management/commit/aab18f108304a0de2de9eb3f45900a141ef5d1d2))
- Adjust github actions ([b570a9d](https://github.com/KomMonitor/data-management/commit/b570a9d5a943dff3377f9cd2a887a95cda63edf3))
- Changed log during feature update ([7dfb176](https://github.com/KomMonitor/data-management/commit/7dfb176da938607961b0804fb2a990dd57038158))
- Mark version as SNAPSHOT again ([af2012d](https://github.com/KomMonitor/data-management/commit/af2012dfe4ee42679cffe18dcb60b91c1d6c9f4e))
- Changed SCM tag information in POM ([6f13250](https://github.com/KomMonitor/data-management/commit/6f13250abbbca3c90612c45ffe903897460c4610))
- [maven-release-plugin] Update CHANGELOG.md ([ad5d20e](https://github.com/KomMonitor/data-management/commit/ad5d20eb37829bab8c87e8aebc6235e7dc8bcee1))
- [maven-release-plugin] prepare release 1.0.0 ([b3ee222](https://github.com/KomMonitor/data-management/commit/b3ee222576dcf3cc56be7a875ac22b9273d31c8a))

### Fixed

- Test ([31b3b23](https://github.com/KomMonitor/data-management/commit/31b3b23451295ab7ac5d5c741745cdbebab6e5e9))
- Fix logging class to RolesManager ([51c1933](https://github.com/KomMonitor/data-management/commit/51c1933ec970f8cda21b4983fc17f581e40f814a))
- Fix mentioning of "topic". It should be role here! ([515a4cf](https://github.com/KomMonitor/data-management/commit/515a4cfaaaa7f0664c25d83fa0b2f8a8805901f9))
- Fix typo in lastUpdate Timestamp  declaration ([ea18847](https://github.com/KomMonitor/data-management/commit/ea18847a974a7dfe5882ac554c051f9103f42e27))
- Fix spelling mistake ([e26f863](https://github.com/KomMonitor/data-management/commit/e26f863baec7ef897db8ef41834f8d76673f2c8b))
- Fix submitting the geojson string. Let Geotools deal with String instead of making InputSTream by ourselves. This prevents END OF FILE ERROR ([6d65ada](https://github.com/KomMonitor/data-management/commit/6d65ada2bced6546d6702dc0f38f9b853e87d1fc))
- Fix implementation error where an infinite loop occured. Also add logging ([0f9f6d0](https://github.com/KomMonitor/data-management/commit/0f9f6d09bf64fb48e0f967500a843ac20495e0fd))
- Fix issue with month. add +1 in order to achieve values between 1-12 ([e8bbde0](https://github.com/KomMonitor/data-management/commit/e8bbde0467ae97bd6addd9112ad507cf1d12d16c))
- Fix type error ([79dee68](https://github.com/KomMonitor/data-management/commit/79dee689ee797535d53033d71c791bbb9320c849))
- Fix error. methods were mixed up ([813b9f2](https://github.com/KomMonitor/data-management/commit/813b9f209b77925d6b829b654d5d06ff2829d792))
- Fix temporal filter implementation ([db8bcab](https://github.com/KomMonitor/data-management/commit/db8bcab044912c2a795a0ce4280737390e81d3c3))
- Fix handling of getValidFeatures for case that no valid features could be found ([1f3ed4a](https://github.com/KomMonitor/data-management/commit/1f3ed4ad44d3707feb8481c8ebdbd9c0a9691ca7))
- TestCommit for IT problem solving ([e8d0174](https://github.com/KomMonitor/data-management/commit/e8d0174583c25e34a4f938b3a7f44ea706d81fde))
- Fix updating feature tables. ([8feca76](https://github.com/KomMonitor/data-management/commit/8feca76d1b5c18a919e8c9bd0b22a12e23531e0a))
- Fix some TODOs and FIXMEs concerning indicators ([40a9bff](https://github.com/KomMonitor/data-management/commit/40a9bffd2d841948caa1d635ac03d81c43c96ecc))
- Fix typo causing failing start ([4acbf1e](https://github.com/KomMonitor/data-management/commit/4acbf1ecc8fe3521db7d879a3c769b437e971e9a))
- Fix copy paste error. of course an individual table has to be created for scripts_requiredgeoresources as well ([2047325](https://github.com/KomMonitor/data-management/commit/20473256538c4c1dece9ecec1925cf1df6fedf84))
- Fix mediaType declaration. set to "application/vnd.geo+json" ([9fdc20e](https://github.com/KomMonitor/data-management/commit/9fdc20e37952d0376985e63f7e194bda8a9366b1))
- Fix false autowiring of static components. THIS IMPEMENTATION IS AGAINST BEST PRACTICE, but a change would be time consuming ([49a2cc9](https://github.com/KomMonitor/data-management/commit/49a2cc998ee837700d031bceb2ec65face06e25f))
- Fix schema declaration. And also introduce static block parsing required resource files on  class use ([85cdb43](https://github.com/KomMonitor/data-management/commit/85cdb4335070c721ce8d0de4328f738fbce17953))
- Test some tweaking of docker compose to eliminate the problem that geoserver connection cannot be established. However it is still not working... ([0bc9ed6](https://github.com/KomMonitor/data-management/commit/0bc9ed64fb252c10e737dfd83992853c28572960))
- Fix problem with geoserver connection in docker network by setting geoserver port back to 8080. also fix declaration of defaultEPSG for Geoserver REST Manager, add missing "EPSG:" before number ([d6b51e6](https://github.com/KomMonitor/data-management/commit/d6b51e6e283268a41c481c83dfdfdfb3b5ead5b0))
- Fix logging syntax ([b4ec806](https://github.com/KomMonitor/data-management/commit/b4ec80620ec7a8d570460670649a5d2589027a86))
- Fix URL setup for WMS, WFS, WCS. add missing "targetWorkspace:" ([cda5a38](https://github.com/KomMonitor/data-management/commit/cda5a38d647dd420fd8302e8ae35a28285f82922))
- Fix OGC service URLS. now they should reduce the service to only contain the specific layer. let them point to get Capabiolities ([731dce7](https://github.com/KomMonitor/data-management/commit/731dce78257d3e4c82294976c618625cf253e616))
- Fix statement to create indicator view ([5a04de6](https://github.com/KomMonitor/data-management/commit/5a04de6066dc8512efa9770b485bae36df6956b2))
- Fix compile error ([8bfedbd](https://github.com/KomMonitor/data-management/commit/8bfedbd537be8ce8651b362b481bc3544d1c11b6))
- Fix database reference for applicabledates. ([ad22a6f](https://github.com/KomMonitor/data-management/commit/ad22a6f827532ce56fe2da8dd9fe4261dfbd54c6))
- Fix false method call ([ddb0bd9](https://github.com/KomMonitor/data-management/commit/ddb0bd93dd708c7f0e63a6c147f34fd15e8cc4b5))
- Fix false indicator date column name. ensure that it is of format yyy-mm-dd even if month and day are below 10 ([0ec95f7](https://github.com/KomMonitor/data-management/commit/0ec95f7e2a66a0f36309dc622ecd21ff5a5fea00))
- Fix an error, where the id instead of the name has been submitted; also fix Schema update, if actually no column has been changed ([048f68c](https://github.com/KomMonitor/data-management/commit/048f68c1d8b70e7f6a3e496e61050a2d320f736b))
- Fix false method use, we check the ID, not the name ([f1d26b3](https://github.com/KomMonitor/data-management/commit/f1d26b387954333165e8d85bcb66f99d0bc97dc6))
- Fix false attributeName selection ([43b0da1](https://github.com/KomMonitor/data-management/commit/43b0da197953f8ba80e491e7c90a11500c38a963))
- Fix mapping for join table joining indicatorMetadata to defaultClassificationItems ([f24e2b5](https://github.com/KomMonitor/data-management/commit/f24e2b5c35660387b19577e9ed4d47c2d27e1a03))
- Fix implementation and publishing of style when updating indicator  features or metadata. fallback to initially created defaultClassification if none was submitted in the request ([9ecf048](https://github.com/KomMonitor/data-management/commit/9ecf048a612242e20344084280b78ea5f909e902))
- Fix procedure to update style when updating indicator metadata ([d3c471c](https://github.com/KomMonitor/data-management/commit/d3c471c14c72963e78013400fd9972398a707641))
- Fix style publishment when updating indicator features if previous data and style have already existed ([50a95b8](https://github.com/KomMonitor/data-management/commit/50a95b87a33ff0e1d68c7a552097ccf3cca47af5))
- Fix content type to application/json ([86ae1fa](https://github.com/KomMonitor/data-management/commit/86ae1fa9a3ebbbc9ceb808508025b82842b2868e))
- Fix bug adding a primary key for indicator table if same fid occurs more than once. now create a new primary key column to guarantee ambiguity ([696d5fe](https://github.com/KomMonitor/data-management/commit/696d5fe0e2e921366c0985299ca3fae30035c5ae))
- Fix basePath ([2dc8850](https://github.com/KomMonitor/data-management/commit/2dc88509de7df1b2490c6efda0094dd2d05e16c1))
- Fix implementation of simplifyGeometries parameter. Use enum names instead of values to instantiate enum object ([95cd3b9](https://github.com/KomMonitor/data-management/commit/95cd3b956a9beefd252e9e562e62679b2f6d7422))
- Fix bug in update georesources requests (checked for name but submitted ID --> change to check id) ([6b60624](https://github.com/KomMonitor/data-management/commit/6b60624e3c3ba3af9556daa9ca98d5abdf177d5d))
- Fix language for code blocks ([0f45c8e](https://github.com/KomMonitor/data-management/commit/0f45c8e2b131136c03d05e00d7c53bb275a716b2))
- Fix updateFeatures (fix insert/apply new Input feature part) ([70c4fdf](https://github.com/KomMonitor/data-management/commit/70c4fdff8001c4781c3d3640f979b65e0c2a14fb))
- Fix false object usage ([acd48ce](https://github.com/KomMonitor/data-management/commit/acd48ceac25ea6c8fec22958a049532bbf4c3b1a))
- Fix implementation of compareDbFeaturesToInputFeatures (always expect full data sets and thus remove any old DB feature whose start time lies within the submitted target time period) ([c1b59f7](https://github.com/KomMonitor/data-management/commit/c1b59f77ab0912a90f86c119daf22fb2088dbe75))
- Fix implementation error of unsupported remove method on unmodifiable collection ([7f01754](https://github.com/KomMonitor/data-management/commit/7f01754b075ddc28605b5183fcab41ac04b8f052))
- Fix NULL pointer if input features do not have the required time properties ([0847875](https://github.com/KomMonitor/data-management/commit/08478751f8244802d7f20420c9ed26f23b070b7f))
- Fix false comparison on index (can also be 0 of course) ([e3b06d2](https://github.com/KomMonitor/data-management/commit/e3b06d29616310f1c968063460bfcfb20c57c352))
- Fix loop index... ([98a6e45](https://github.com/KomMonitor/data-management/commit/98a6e45f18b532dfcfb0607d9a417451eda2f81f))
- Fix null pointer / invalid array range; first check if subsequent feature exists ([a4d6f5e](https://github.com/KomMonitor/data-management/commit/a4d6f5e402a17c2e8a514a404dbe1ef9aaff8d25))
- Fix compile error due to previous fix ([4940ed5](https://github.com/KomMonitor/data-management/commit/4940ed54c40449f66987065d5fb8f4c59e696288))
- Fix missing semicolon ([c360805](https://github.com/KomMonitor/data-management/commit/c3608052633443f896f544198953f366c6294f78))
- Fix updateIndicators --> recreate view was missing + refactor code parts ([c0f9bdb](https://github.com/KomMonitor/data-management/commit/c0f9bdb78849303761993e8f10994939e24edb83))
- Fix typo ([eb8179f](https://github.com/KomMonitor/data-management/commit/eb8179fd7972fa1fea425963a14b8d6146cc3642))
- Fix big letter usage ([5d10dc4](https://github.com/KomMonitor/data-management/commit/5d10dc4a31b9bd4df0f30ecdc93abccaab83c913))
- Fix NullPointer in sortSpatialUnits; also ensure that if spatial unit order is not properly set up or error occurs, then at least return all spatial units with partially wrong order ([c4ff300](https://github.com/KomMonitor/data-management/commit/c4ff3002ee3b26e07788871cc9da0142e90e5f59))
- Fix port configuration for database access according to issue #2 ([500803a](https://github.com/KomMonitor/data-management/commit/500803a3a93ee1fc1fbf8c5c37652e3b7a59d867))
- Fix spelling mistake and extract local size variable ([95a74f5](https://github.com/KomMonitor/data-management/commit/95a74f5594418856f9466fb8c180e82d6eb3b69b))
- Fix missing swagger topic modeling of subtopics and topicType ([5ca221c](https://github.com/KomMonitor/data-management/commit/5ca221c468d8a278eec12d5a3fb6fddda02d8f21))
- Fix ConcurrentModificationException caused by iterating over requiredResources and Deleting them simultaneously. ([d31182d](https://github.com/KomMonitor/data-management/commit/d31182d26f54e724e66ab4a30ef5fdc70669e790))
- Fix endDate filter for periodOfValidity initialization ([16c7671](https://github.com/KomMonitor/data-management/commit/16c76719cc499c7c7d6b2c73e7468231ea358d54))
- Fix log statement - add missing parameter ([2ed6f57](https://github.com/KomMonitor/data-management/commit/2ed6f573a6f5effc1938639c29824960789bffcc))
- Fix property comparison for edit feature request by ignoring any KomMonitor specific property except name ([cba2ae6](https://github.com/KomMonitor/data-management/commit/cba2ae60fb48f1304b3b7599913ca1187cfdf722))
- Fix ocurring NullPointerException if no indicatorValues array was specified in POST indicators ([589cb56](https://github.com/KomMonitor/data-management/commit/589cb56cba4a4854ac30dfc13156e2989aa6d215))
- Fix applicable timestamp names for indicators --> remove DATE_ prefix generated from IndicatorDatabase method to only have the date ([a1de3de](https://github.com/KomMonitor/data-management/commit/a1de3deaaaec782196b08804cf3e2dd05f644cb8))
- Fix error when importing GeoJSON FeatureCollection via GeoTools and schema error occurs --> use geojson-jackson to create GeoTools SimpleFeatureCollection feature by feature ([94b1319](https://github.com/KomMonitor/data-management/commit/94b1319114f65791a7cb527aba00e1b7b1bc9446))
- Fix spatial resource mapping between jackson geojson and geotools geojson collections ([413e4de](https://github.com/KomMonitor/data-management/commit/413e4de64e1446056324264936008efe98a7c3fa))
- Fix mssing setting of AOI olor ([16e8991](https://github.com/KomMonitor/data-management/commit/16e899117402eb249d6eba40b4665586140dcab7))
- Fix method spelling mistake ([99727d3](https://github.com/KomMonitor/data-management/commit/99727d348a375ca34d7c48f14c292258e55bae65))
- Fix ocurring NULL Pointer Exception, if the dbFeature does not have an ID property ([87a9d81](https://github.com/KomMonitor/data-management/commit/87a9d81f75c6446c1acebc6f15ff70e05dfd7b9f))
- Fix an issue with edit indicator metadata --> only if changes to key properties have been detected check if the changed parameters are already existing in db and hence produce an error ([4f62cae](https://github.com/KomMonitor/data-management/commit/4f62cae58b7ffd1f58562bfc22571a9cce5bf16c))
- Fix false if check negation ([789e26c](https://github.com/KomMonitor/data-management/commit/789e26cd8a8db3450e151dff1507160433cc490e))
- Fix duplicate errors for indicator timestamps and tags by strictly using HashSet ([e12e8e3](https://github.com/KomMonitor/data-management/commit/e12e8e39bf49350084105154f84cc33c968b95d1))
- Fix loiWidth NullPointer ([fd3895f](https://github.com/KomMonitor/data-management/commit/fd3895fa59299d13c8209caf5dbf436f1304d248))
- Fix update logic wrt NullPointer exceptions and the fact that new spatialResource properties were not set on update ([de6b9fc](https://github.com/KomMonitor/data-management/commit/de6b9fca9f89b18abc487528dba13015acb3e3b0))
- Fix missing check for array size when inserting a new COMPUTATION indicator ([b9029e8](https://github.com/KomMonitor/data-management/commit/b9029e8ec300c762415387820c4beac96873a3a5))
- Fix issue when availableDates has size 0 ([2827905](https://github.com/KomMonitor/data-management/commit/28279054971280a6762ab0b6df50b2564e77fa90))
- Fix show stopping issues when deleting indicaor timestamps ([014be65](https://github.com/KomMonitor/data-management/commit/014be65a64d84057f1b744bf8e165c5693e81e53))
- Fix prepared statement ([6db09c4](https://github.com/KomMonitor/data-management/commit/6db09c4f2312a8cb86115e23671678a947578609))
- Fix ALTER table add column statement ([08f9231](https://github.com/KomMonitor/data-management/commit/08f923111c4ecea89ce2594f8e2b28bc5862a3bb))
- Fix dependency issues by adding another geotools repo ([8044a0b](https://github.com/KomMonitor/data-management/commit/8044a0ba0b1c84ddf21130e2489fc30076c6c9f7))
- Fix dependency issue for Java 9+ ([7678101](https://github.com/KomMonitor/data-management/commit/7678101ca275f7f0c9b487ab50bf8237a284b7e7))
- Fix public path ([88b623a](https://github.com/KomMonitor/data-management/commit/88b623a7d74f8e0a3067113d0d93139591e08f69))
- Fix function argument order causing georesource GeoJSON fetches to fail due to oversized http headers ([54edadc](https://github.com/KomMonitor/data-management/commit/54edadc4f337cb2b19c4e5b5447f4e5052763da2))
- Fix RBAC for indicator features ([8dd4875](https://github.com/KomMonitor/data-management/commit/8dd487539e5b1a51204ec2803cd2faa4b762b5fa))
- Fix possible NullPointerException during date comparison ([f261ccb](https://github.com/KomMonitor/data-management/commit/f261ccb3f7420b962332ccaa59870df1956e78f1))
- Fix possible NullPointer error with extra try/catch block ([cf855f0](https://github.com/KomMonitor/data-management/commit/cf855f095fc82dc4ee58c3b2befe2c2446c089cc))
- Fix NULL pointer exception if referenced indicator ID does not exist ([3564d07](https://github.com/KomMonitor/data-management/commit/3564d07c3ec72905e39511adb4e86d41b791c015))
- Fix temporal comparison when retrieving validFeatures for certain date. only check for same day, ignoring any time details ([453a160](https://github.com/KomMonitor/data-management/commit/453a16025191ab25a2912930d6b9475fa0df0cbd))
- Fix response type of date properties within GeoJSON responses. only return dates without timestamps ([defe701](https://github.com/KomMonitor/data-management/commit/defe70126789748e73849fefbf367aa202de9671))
- Fix date column definitions for validity period columns - use java.sql.date to  create SQL date columns ignoring any timestamp details ([a7b2c05](https://github.com/KomMonitor/data-management/commit/a7b2c05932f4e1e633136088bbb0e30e641fd01b))
- Fix SQL data type mapping for script inputs, as String based description and defaultValue should be stored as text not varchar due to limited content length ([98b9651](https://github.com/KomMonitor/data-management/commit/98b9651fb0648d1819a47a3e0f8dcafe9115f02f))
- Fix keycloak setting for processing-scripts ([998241e](https://github.com/KomMonitor/data-management/commit/998241ee311e6c39fee525a31e25cf9f8b1b85f2))
- Fix logging properties and remove -esh properties file ([9ba647f](https://github.com/KomMonitor/data-management/commit/9ba647f5cd5186cbaefa991d2380faaf6750557f))
- Fix API endpoint for update indicator display order ([2378caf](https://github.com/KomMonitor/data-management/commit/2378caf8c2bc763869c5ed24362a4b0f92627610))

### Removed

- Remove check for acceptHeader for DELETE requests ([2f7192e](https://github.com/KomMonitor/data-management/commit/2f7192e57fff2113f3e58bd6af8386e3d7ff5790))
- Remove false query method, which required a non existing property ([a411d55](https://github.com/KomMonitor/data-management/commit/a411d550ad595b04cc5f7c13f2d26b9f1df1c21e))
- Remove test resources that contain invalid geometry objects ([0189fc4](https://github.com/KomMonitor/data-management/commit/0189fc46abd3e3efd468beffb309399569428c71))
- Remove some unneeded TODOs ([bd3e534](https://github.com/KomMonitor/data-management/commit/bd3e534a2517f848ec07986741f667cd26c74d9b))
- Remove false check of accept header = json, when byte[] is returned ([7d4de99](https://github.com/KomMonitor/data-management/commit/7d4de996cafeb7f78ff84b9f9276bad84c34828d))
- Remove command to recreate indicator table. This is not required anymore as we do not have a view anymore ([2fd5aee](https://github.com/KomMonitor/data-management/commit/2fd5aee52d4fc72b06e05db9b374bb6f3439fc5c))
- Remove concrete indicator value settings, this is necessary because the classification has to be computed for each spatial unit of an indicator. ([0dff554](https://github.com/KomMonitor/data-management/commit/0dff5541172e34442a9c57c6209deb6221cf0a86))
- Remove unneccesary log statements ([b6b003b](https://github.com/KomMonitor/data-management/commit/b6b003b81497aaec9570d840f18753a387401e01))
- Remove if clauses for add / update indicator. if we have no write access (e.g. due to missing primary key on value tables) program must throw error ([f5f4490](https://github.com/KomMonitor/data-management/commit/f5f4490b8ad61ec49cbc3ae958c9af62aa5fb732))
- Remove topic query parameter in swagger spec due to data model changes ([f4cfc69](https://github.com/KomMonitor/data-management/commit/f4cfc69e099264bc27066c088e93446db6cdf333))
- Remove examples with NULL values as it crashes swagger ui ([4382212](https://github.com/KomMonitor/data-management/commit/4382212a860d2cef70123fe650df32cb9e6129ef))
- Fix topic deletion: remove subTopic relation from parent object when deleting a subTopic ([71328f8](https://github.com/KomMonitor/data-management/commit/71328f82a317bb6f578489374137a55c7e4c0f49))
- Remove fetchType EAGER from topics and make sure that @ElementCollection properties are instantiated as HashSet, not as ArrayList in order to prevent duplicate entries ([2bbcc7e](https://github.com/KomMonitor/data-management/commit/2bbcc7e0af3dbcd0c459d1b5c13d98007ea4c31a))
- Remove validity check in updateTopic ([e31508f](https://github.com/KomMonitor/data-management/commit/e31508fca600b5eac73e969c939b659b41ed8389))
- Remove security configs ([24def7d](https://github.com/KomMonitor/data-management/commit/24def7d29c62f6631bf82de91150792ed791295d))
- Remove spring security dependency ([040a6eb](https://github.com/KomMonitor/data-management/commit/040a6eb59163de5d8d25e4063b8a01b4743e7332))
- Remove unneeded role properties ([2a72170](https://github.com/KomMonitor/data-management/commit/2a72170803bb5eb64590f763c957f99e166f79e0))
- Remove unneeded privileges entity and repository ([c8d38fa](https://github.com/KomMonitor/data-management/commit/c8d38fa568a5d9377835da8e6588d0c5633a59e5))
- Remove cascading persistence operations for related indicator roles ([b380a8f](https://github.com/KomMonitor/data-management/commit/b380a8f293c53082dc2ba639e39378f34e128455))
- Remove old files ([820d309](https://github.com/KomMonitor/data-management/commit/820d309a1c58c275179f7c23504e6ec725530b35))
- Remove TOC as on dockerhub links in TOC do not work properly ([b02c3f5](https://github.com/KomMonitor/data-management/commit/b02c3f5ee590d374ea18866186dca798846f41d3))

[5.2.8]: https://github.com/KomMonitor/data-management/compare/v5.2.7..5.2.8
[5.2.7]: https://github.com/KomMonitor/data-management/compare/v5.2.6..v5.2.7
[5.2.6]: https://github.com/KomMonitor/data-management/compare/v5.2.5..v5.2.6
[5.2.5]: https://github.com/KomMonitor/data-management/compare/v5.2.4..v5.2.5
[5.2.4]: https://github.com/KomMonitor/data-management/compare/v5.2.3..v5.2.4
[5.2.3]: https://github.com/KomMonitor/data-management/compare/v5.2.2..v5.2.3
[5.2.2]: https://github.com/KomMonitor/data-management/compare/v5.2.1..v5.2.2
[5.2.1]: https://github.com/KomMonitor/data-management/tree/v5.2.1
[5.2.0]: https://github.com/KomMonitor/data-management/compare/v5.1.6..v5.2.0
[5.1.6]: https://github.com/KomMonitor/data-management/tree/v5.1.6
[5.1.5]: https://github.com/KomMonitor/data-management/compare/v5.1.4..v5.1.5
[5.1.4]: https://github.com/KomMonitor/data-management/compare/v5.1.3..v5.1.4
[5.1.3]: https://github.com/KomMonitor/data-management/compare/v5.1.2..v5.1.3
[5.1.2]: https://github.com/KomMonitor/data-management/compare/v5.1.1..v5.1.2
[5.1.1]: https://github.com/KomMonitor/data-management/compare/v5.1.0..v5.1.1
[5.1.0]: https://github.com/KomMonitor/data-management/compare/v4.1.5..v5.1.0
[4.1.5]: https://github.com/KomMonitor/data-management/compare/v4.1.4..v4.1.5
[4.1.4]: https://github.com/KomMonitor/data-management/compare/v4.1.3..v4.1.4
[4.1.3]: https://github.com/KomMonitor/data-management/compare/v4.1.2..v4.1.3
[4.1.2]: https://github.com/KomMonitor/data-management/compare/v4.1.1..v4.1.2
[4.1.1]: https://github.com/KomMonitor/data-management/compare/v5.0.0..v4.1.1
[5.0.0]: https://github.com/KomMonitor/data-management/compare/v4.1.0..v5.0.0
[4.1.0]: https://github.com/KomMonitor/data-management/compare/v4.0.1..v4.1.0
[4.0.1]: https://github.com/KomMonitor/data-management/compare/v4.0.0..v4.0.1
[4.0.0]: https://github.com/KomMonitor/data-management/compare/v3.4.1..v4.0.0
[3.4.1]: https://github.com/KomMonitor/data-management/compare/v3.4.0..v3.4.1
[3.4.0]: https://github.com/KomMonitor/data-management/compare/v3.3.1..v3.4.0
[3.3.1]: https://github.com/KomMonitor/data-management/compare/v3.3.0..v3.3.1
[3.3.0]: https://github.com/KomMonitor/data-management/compare/v3.2.1..v3.3.0
[3.2.1]: https://github.com/KomMonitor/data-management/compare/v3.2.0..v3.2.1
[3.2.0]: https://github.com/KomMonitor/data-management/compare/v3.1.0..v3.2.0
[3.1.0]: https://github.com/KomMonitor/data-management/compare/v3.0.0..v3.1.0
[3.0.0]: https://github.com/KomMonitor/data-management/compare/v2.1.8..v3.0.0
[2.1.8]: https://github.com/KomMonitor/data-management/compare/v2.1.7..v2.1.8
[2.1.7]: https://github.com/KomMonitor/data-management/compare/v2.1.6..v2.1.7
[2.1.6]: https://github.com/KomMonitor/data-management/compare/v2.1.5..v2.1.6
[2.1.5]: https://github.com/KomMonitor/data-management/compare/v2.1.4..v2.1.5
[2.1.4]: https://github.com/KomMonitor/data-management/compare/v2.1.3..v2.1.4
[2.1.3]: https://github.com/KomMonitor/data-management/compare/v2.1.2..v2.1.3
[2.1.2]: https://github.com/KomMonitor/data-management/compare/v2.1.1..v2.1.2
[2.1.1]: https://github.com/KomMonitor/data-management/compare/v2.1.0..v2.1.1
[2.1.0]: https://github.com/KomMonitor/data-management/compare/v2.0.0..v2.1.0
[2.0.0]: https://github.com/KomMonitor/data-management/compare/v1.2.2..v2.0.0
[1.2.2]: https://github.com/KomMonitor/data-management/compare/v1.2.1..v1.2.2
[1.2.1]: https://github.com/KomMonitor/data-management/compare/1.2.0..v1.2.1
[1.2.0]: https://github.com/KomMonitor/data-management/compare/1.1.0..1.2.0
[1.1.0]: https://github.com/KomMonitor/data-management/compare/1.0.0..1.1.0
[1.0.0]: https://github.com/KomMonitor/data-management/compare/v6.0.0-SNAPSHOT..1.0.0

<!-- generated by git-cliff -->
